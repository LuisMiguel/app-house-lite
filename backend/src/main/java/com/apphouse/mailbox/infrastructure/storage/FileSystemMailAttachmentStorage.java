package com.apphouse.mailbox.infrastructure.storage;

import com.apphouse.mailbox.domain.model.MailAttachmentDownloadException;
import com.apphouse.mailbox.domain.port.out.MailAttachmentStoragePort;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Set;

/**
 * Almacenamiento local de adjuntos bajo un directorio base configurable. Sanea el nombre original,
 * deriva la ruta relativa de ids internos numéricos, rechaza rutas absolutas, {@code ..}, caracteres
 * inválidos y symlinks que escapen del directorio base, y escribe de forma atómica mediante un
 * temporal en el mismo directorio. Nunca registra el contenido ni rutas absolutas.
 */
public class FileSystemMailAttachmentStorage implements MailAttachmentStoragePort {

    private static final int MAX_FILENAME_LENGTH = 100;
    private static final Set<String> RESERVED_NAMES = Set.of(
            "CON", "PRN", "AUX", "NUL",
            "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9");

    private final Path baseDir;

    public FileSystemMailAttachmentStorage(Path baseDir) {
        if (baseDir == null) {
            throw new IllegalArgumentException("Attachment base dir is required");
        }
        String raw = baseDir.toString();
        if (raw.isBlank()) {
            throw new IllegalArgumentException("Attachment base dir must not be blank");
        }
        this.baseDir = baseDir.toAbsolutePath().normalize();
    }

    @Override
    public String store(
            Long accountId, Long messageId, Long attachmentId, String filename, byte[] content) {
        requirePositiveId(accountId, "accountId");
        requirePositiveId(messageId, "messageId");
        requirePositiveId(attachmentId, "attachmentId");
        if (content == null) {
            throw new IllegalArgumentException("Attachment content is required");
        }
        String safeName = sanitizeFilename(filename, attachmentId);
        String relativePath = accountId + "/" + messageId + "/" + attachmentId + "/" + safeName;
        Path target = resolveSafe(relativePath);
        Path parent = target.getParent();
        Path temp = null;
        try {
            Files.createDirectories(parent);
            verifyWithinBase(parent);
            temp = Files.createTempFile(parent, ".attachment-", ".tmp");
            try (FileChannel channel = FileChannel.open(
                    temp,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                ByteBuffer buffer = ByteBuffer.wrap(content);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            if (Thread.currentThread().isInterrupted()) {
                deleteQuietly(temp);
                throw new MailAttachmentDownloadException("Attachment storage write cancelled");
            }
            moveAtomically(temp, target);
            temp = null;
            return relativePath;
        } catch (IOException ex) {
            throw new MailAttachmentDownloadException("Attachment storage write failed", ex);
        } finally {
            if (temp != null) {
                deleteQuietly(temp);
            }
        }
    }

    @Override
    public boolean exists(String relativePath) {
        Path target = resolveSafe(relativePath);
        verifyWithinBase(target);
        if (Files.isSymbolicLink(target)) {
            throw unsafePath();
        }
        return Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS);
    }

    @Override
    public byte[] read(String relativePath) {
        Path target = resolveSafe(relativePath);
        verifyWithinBase(target);
        if (Files.isSymbolicLink(target) || !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new MailAttachmentDownloadException("Attachment file is not available");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new MailAttachmentDownloadException("Attachment storage read failed", ex);
        }
    }

    @Override
    public void delete(String relativePath) {
        Path target = resolveSafe(relativePath);
        verifyWithinBase(target);
        if (Files.isSymbolicLink(target)) {
            throw unsafePath();
        }
        if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new MailAttachmentDownloadException("Attachment storage path is not a file");
        }
        try {
            Files.delete(target);
        } catch (IOException ex) {
            throw new MailAttachmentDownloadException("Attachment storage delete failed", ex);
        }
    }

    static String sanitizeFilename(String filename, Long attachmentId) {
        String fallback = "attachment-" + attachmentId;
        if (filename == null) {
            return fallback;
        }
        StringBuilder builder = new StringBuilder(filename.length());
        for (int i = 0; i < filename.length(); i++) {
            char c = filename.charAt(i);
            if (c == '/' || c == '\\' || c == 0 || Character.isISOControl(c)) {
                builder.append('_');
            } else if (isSafeChar(c)) {
                builder.append(c);
            } else {
                builder.append('_');
            }
        }
        String candidate = builder.toString().replaceAll("\\.{2,}", "_");
        candidate = stripLeadingDotsAndDashes(candidate);
        candidate = stripTrailingDots(candidate);
        if (candidate.length() > MAX_FILENAME_LENGTH) {
            candidate = stripTrailingDots(candidate.substring(0, MAX_FILENAME_LENGTH));
        }
        if (candidate.isBlank()
                || candidate.equals(".")
                || candidate.equals("..")
                || candidate.chars().noneMatch(Character::isLetterOrDigit)
                || isReservedName(candidate)) {
            return fallback;
        }
        return candidate;
    }

    private static boolean isSafeChar(char c) {
        return (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9')
                || c == '.'
                || c == '_'
                || c == '-';
    }

    private static String stripLeadingDotsAndDashes(String value) {
        int index = 0;
        while (index < value.length() && (value.charAt(index) == '.' || value.charAt(index) == '-')) {
            index++;
        }
        return value.substring(index);
    }

    private static String stripTrailingDots(String value) {
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '.') {
            end--;
        }
        return value.substring(0, end);
    }

    private static boolean isReservedName(String candidate) {
        int dot = candidate.indexOf('.');
        String base = (dot >= 0 ? candidate.substring(0, dot) : candidate).toUpperCase(Locale.ROOT);
        return RESERVED_NAMES.contains(base);
    }

    private Path resolveSafe(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw unsafePath();
        }
        if (relativePath.indexOf('\0') >= 0 || relativePath.contains("\\")) {
            throw unsafePath();
        }
        Path relative;
        try {
            relative = Path.of(relativePath);
        } catch (InvalidPathException ex) {
            throw new MailAttachmentDownloadException("Attachment storage path is invalid", ex);
        }
        if (relative.isAbsolute()) {
            throw unsafePath();
        }
        for (Path segment : relative) {
            String name = segment.toString();
            if (name.isEmpty() || name.equals(".") || name.equals("..")) {
                throw unsafePath();
            }
        }
        Path resolved = baseDir.resolve(relative).normalize();
        if (!resolved.startsWith(baseDir) || resolved.equals(baseDir)) {
            throw unsafePath();
        }
        return resolved;
    }

    private void verifyWithinBase(Path path) {
        try {
            Path baseReal = Files.exists(baseDir) ? baseDir.toRealPath() : baseDir;
            Path existing = path;
            while (existing != null && !Files.exists(existing, LinkOption.NOFOLLOW_LINKS)) {
                existing = existing.getParent();
            }
            if (existing == null) {
                return;
            }
            Path existingReal = existing.toRealPath();
            if (!existingReal.startsWith(baseReal)) {
                throw unsafePath();
            }
        } catch (IOException ex) {
            throw new MailAttachmentDownloadException("Attachment storage path is invalid", ex);
        }
    }

    private void moveAtomically(Path temp, Path target) throws IOException {
        try {
            Files.move(
                    temp,
                    target,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void requirePositiveId(Long value, String name) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException("Attachment " + name + " must be positive");
        }
    }

    private static MailAttachmentDownloadException unsafePath() {
        return new MailAttachmentDownloadException("Attachment storage path is not allowed");
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Nothing else can be done while cleaning a temporary file.
        }
    }
}
