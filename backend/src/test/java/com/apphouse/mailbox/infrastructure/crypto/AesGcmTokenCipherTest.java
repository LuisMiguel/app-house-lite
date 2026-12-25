package com.apphouse.mailbox.infrastructure.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.apphouse.mailbox.domain.model.TokenCipherException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class AesGcmTokenCipherTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef"
            .getBytes(StandardCharsets.UTF_8);
    private static final byte[] OTHER_KEY = "abcdef0123456789abcdef0123456789"
            .getBytes(StandardCharsets.UTF_8);

    private final AesGcmTokenCipher cipher = new AesGcmTokenCipher(KEY);

    @Test
    void roundTripsTokenWithoutStoringPlaintext() {
        String token = "refresh-token-value-123";

        String encrypted = cipher.encrypt(token);

        assertThat(encrypted).isNotEqualTo(token).doesNotContain(token);
        assertThat(cipher.encrypt(token)).isNotEqualTo(encrypted);
        assertThat(cipher.decrypt(encrypted)).isEqualTo(token);
    }

    @Test
    void payloadContainsRandomTwelveByteIvFollowedByCiphertextAndTag() {
        String encrypted = cipher.encrypt("a");

        byte[] payload = Base64.getDecoder().decode(encrypted);

        assertThat(payload.length).isEqualTo(12 + 1 + 16);
    }

    @Test
    void decryptRejectsTamperedCiphertextWithoutLeakingContent() {
        String encrypted = cipher.encrypt("secret-token");
        byte[] payload = Base64.getDecoder().decode(encrypted);
        payload[payload.length - 1] = (byte) (payload[payload.length - 1] ^ 1);
        String tampered = Base64.getEncoder().encodeToString(payload);

        assertThatThrownBy(() -> cipher.decrypt(tampered))
                .isInstanceOf(TokenCipherException.class)
                .hasMessageNotContaining("secret-token")
                .hasMessageNotContaining(tampered);
    }

    @Test
    void decryptRejectsCiphertextEncryptedWithAnotherKey() {
        String encrypted = cipher.encrypt("secret-token");
        AesGcmTokenCipher other = new AesGcmTokenCipher(OTHER_KEY);

        assertThatThrownBy(() -> other.decrypt(encrypted))
                .isInstanceOf(TokenCipherException.class)
                .hasMessageNotContaining("secret-token")
                .hasMessageNotContaining(encrypted);
    }

    @Test
    void rejectsInvalidPlaintextAndMalformedCiphertext() {
        assertThatThrownBy(() -> cipher.encrypt(null))
                .isInstanceOf(TokenCipherException.class);
        assertThatThrownBy(() -> cipher.encrypt(""))
                .isInstanceOf(TokenCipherException.class);
        assertThatThrownBy(() -> cipher.decrypt(null))
                .isInstanceOf(TokenCipherException.class);
        assertThatThrownBy(() -> cipher.decrypt("  "))
                .isInstanceOf(TokenCipherException.class);
        assertThatThrownBy(() -> cipher.decrypt("not-base64!!"))
                .isInstanceOf(TokenCipherException.class);
        assertThatThrownBy(() -> cipher.decrypt(
                Base64.getEncoder().encodeToString(new byte[12])))
                .isInstanceOf(TokenCipherException.class);
        assertThatThrownBy(() -> cipher.decrypt(
                Base64.getEncoder().encodeToString(new byte[5])))
                .isInstanceOf(TokenCipherException.class);
    }

    @Test
    void constructorRequiresExactlyThirtyTwoByteKey() {
        assertThatThrownBy(() -> new AesGcmTokenCipher(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AesGcmTokenCipher(new byte[31]))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AesGcmTokenCipher(new byte[33]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void keyBytesAreClonedOnConstruction() {
        byte[] key = KEY.clone();
        AesGcmTokenCipher local = new AesGcmTokenCipher(key);
        key[0] = 0;

        String encrypted = local.encrypt("value");

        assertThat(local.decrypt(encrypted)).isEqualTo("value");
    }
}
