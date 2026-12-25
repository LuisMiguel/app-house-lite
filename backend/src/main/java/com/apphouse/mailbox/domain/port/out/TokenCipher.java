package com.apphouse.mailbox.domain.port.out;

/**
 * Puerto de cifrado y descifrado de tokens de refresco. Los fallos nunca exponen el contenido.
 */
public interface TokenCipher {

    String encrypt(String plaintext);

    String decrypt(String ciphertext);
}
