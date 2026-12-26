package com.apphouse.mailbox.infrastructure.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailbox.domain.model.MailAttachmentDownloadException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileSystemMailAttachmentStorageTest {

    @TempDir
    Path baseDir;

    @Test
    void storesAtomicallyAndReadsBackRelativePath() throws IOException {
        FileSystemMailAttachmentStorage storage =
                new FileSystemMailAttachmentStorage(baseDir);
        byte[] content = "hello attachment".getBytes(StandardCharsets.UTF_8);

        String relative = storage.store(7L, 11L, 21L, "factura 2026.pdf", content);

        assertThat(relative).isEqualTo("7/11/21/factura_2026.pdf");
        assertThat(storage.exists(relative)).isTrue();
        assertThat(storage.read(relative)).isEqualTo(content);
        Path target = baseDir.resolve(relative);
        assertThat(Files.readAllBytes(target)).isEqualTo(content);
        Path directory = target.getParent();
        try (Stream<Path> files = Files.list(directory)) {
            List<Path> entries = files.toList();
            assertThat(entries).containsExactly(target);
        }
    }

    @Test
    void overwritesExistingFileAtomicallyOnRetry() {
        FileSystemMailAttachmentStorage storage =
                new FileSystemMailAttachmentStorage(baseDir);
        byte[] first = "first".getBytes(StandardCharsets.UTF_8);
        byte[] second = "second-version".getBytes(StandardCharsets.UTF_8);

        String path1 = storage.store(7L, 11L, 21L, "file.txt", first);
        String path2 = storage.store(7L, 11L, 21L, "file.txt", second);

        assertThat(path2).isEqualTo(path1);
        assertThat(storage.read(path1)).isEqualTo(second);
    }

    @Test
    void sanitizesFilenamesAndPreventsTraversal() {
        assertThat(FileSystemMailAttachmentStorage.sanitizeFilename("../../etc/passwd", 21L))
                .doesNotContain("/")
                .doesNotContain("..")
                .matches("[A-Za-z0-9._-]+");
        assertThat(FileSystemMailAttachmentStorage.sanitizeFilename("..\\..\\windows\\cmd.exe", 21L))
                .doesNotContain("\\")
                .doesNotContain("..");
        assertThat(FileSystemMailAttachmentStorage.sanitizeFilename("", 21L))
                .isEqualTo("attachment-21");
        assertThat(FileSystemMailAttachmentStorage.sanitizeFilename(null, 21L))
                .isEqualTo("attachment-21");
        assertThat(FileSystemMailAttachmentStorage.sanitizeFilename("..", 21L))
                .isEqualTo("attachment-21");
        assertThat(FileSystemMailAttachmentStorage.sanitizeFilename("CON.txt", 21L))
                .isEqualTo("attachment-21");
        assertThat(FileSystemMailAttachmentStorage.sanitizeFilename("a".repeat(300), 21L))
                .hasSizeLessThanOrEqualTo(100);
        assertThat(FileSystemMailAttachmentStorage.sanitizeFilename("bad\u0000\nname", 21L))
                .doesNotContain("\u0000")
                .doesNotContain("\n");

        FileSystemMailAttachmentStorage storage =
                new FileSystemMailAttachmentStorage(baseDir);
        String relative = storage.store(
                7L, 11L, 21L, "../../etc/passwd", "x".getBytes(StandardCharsets.UTF_8));

        assertThat(relative).startsWith("7/11/21/");
        assertThat(storage.exists(relative)).isTrue();
        assertThat(baseDir.resolve(relative).normalize().startsWith(baseDir.normalize()))
                .isTrue();
    }

    @Test
    void rejectsUnsafeRelativePathsForEveryOperation() {
        FileSystemMailAttachmentStorage storage =
                new FileSystemMailAttachmentStorage(baseDir);

        for (String unsafe : List.of(
                "../outside", "/etc/passwd", "7/../../escape", "", "  ", "7\\11\\file",
                "./file", "7/./11/file")) {
            assertThatThrownBy(() -> storage.exists(unsafe))
                    .as("exists %s", unsafe)
                    .isInstanceOf(MailAttachmentDownloadException.class);
            assertThatThrownBy(() -> storage.read(unsafe))
                    .as("read %s", unsafe)
                    .isInstanceOf(MailAttachmentDownloadException.class);
            assertThatThrownBy(() -> storage.delete(unsafe))
                    .as("delete %s", unsafe)
                    .isInstanceOf(MailAttachmentDownloadException.class);
        }
    }

    @Test
    void rejectsSymlinkEscapingBaseDirectory() throws IOException {
        Path outsideDir = Files.createTempDirectory("outside-attachments");
        Path outsideFile = Files.createFile(outsideDir.resolve("secret.txt"));
        Files.writeString(outsideFile, "secret");
        Files.createSymbolicLink(baseDir.resolve("escape"), outsideDir);
        FileSystemMailAttachmentStorage storage =
                new FileSystemMailAttachmentStorage(baseDir);

        assertThatThrownBy(() -> storage.exists("escape/secret.txt"))
                .isInstanceOf(MailAttachmentDownloadException.class);
        assertThatThrownBy(() -> storage.read("escape/secret.txt"))
                .isInstanceOf(MailAttachmentDownloadException.class);
        assertThatThrownBy(() -> storage.delete("escape/secret.txt"))
                .isInstanceOf(MailAttachmentDownloadException.class);
        assertThat(Files.exists(outsideFile)).isTrue();
    }

    @Test
    void missingFileReturnsFalseIsNotReadableAndDeletesWithoutError() {
        FileSystemMailAttachmentStorage storage =
                new FileSystemMailAttachmentStorage(baseDir);

        assertThat(storage.exists("7/11/21/missing.pdf")).isFalse();
        assertThatThrownBy(() -> storage.read("7/11/21/missing.pdf"))
                .isInstanceOf(MailAttachmentDownloadException.class);
        storage.delete("7/11/21/missing.pdf");
    }

    @Test
    void deletesExistingFile() {
        FileSystemMailAttachmentStorage storage =
                new FileSystemMailAttachmentStorage(baseDir);
        String relative = storage.store(
                7L, 11L, 21L, "file.pdf", "data".getBytes(StandardCharsets.UTF_8));

        storage.delete(relative);

        assertThat(storage.exists(relative)).isFalse();
        storage.delete(relative);
    }

    @Test
    void validatesConstructorAndStoreArguments() {
        assertThatThrownBy(() -> new FileSystemMailAttachmentStorage(null))
                .isInstanceOf(IllegalArgumentException.class);
        FileSystemMailAttachmentStorage storage =
                new FileSystemMailAttachmentStorage(baseDir);
        assertThatThrownBy(() -> storage.store(0L, 1L, 2L, "f", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.store(1L, null, 2L, "f", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.store(1L, 2L, 3L, "f", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
