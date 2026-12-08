package com.teamboard.domain.notification.push;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class WebPushCryptoTest {

    /** 브라우저(수신자) 쪽 RFC 8291 복호화. 테스트에서 암호화가 맞는지 확인할 때 씁니다. */
    static byte[] decrypt(byte[] body, KeyPair uaKeys, byte[] authSecret) throws Exception {
        ByteBuffer buf = ByteBuffer.wrap(body);
        byte[] salt = new byte[16];
        buf.get(salt);
        buf.getInt(); // record size
        byte[] asPublic = new byte[buf.get()];
        buf.get(asPublic);
        byte[] cipherText = new byte[buf.remaining()];
        buf.get(cipherText);

        KeyAgreement ka = KeyAgreement.getInstance("ECDH");
        ka.init(uaKeys.getPrivate());
        ka.doPhase(WebPushCrypto.decodePublic(asPublic), true);
        byte[] uaPublic = WebPushCrypto.encodePublic((ECPublicKey) uaKeys.getPublic());
        byte[] keyInfo = WebPushCrypto.concat("WebPush: info".getBytes(StandardCharsets.US_ASCII), new byte[] {0},
                uaPublic, asPublic);
        byte[] ikm = WebPushCrypto.hkdf(authSecret, ka.generateSecret(), keyInfo, 32);
        byte[] cek = WebPushCrypto.hkdf(salt, ikm, WebPushCrypto.info("Content-Encoding: aes128gcm"), 16);
        byte[] nonce = WebPushCrypto.hkdf(salt, ikm, WebPushCrypto.info("Content-Encoding: nonce"), 12);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] plain = cipher.doFinal(cipherText);
        assertThat(plain[plain.length - 1]).isEqualTo((byte) 2); // 마지막 레코드 구분자
        return Arrays.copyOf(plain, plain.length - 1);
    }

    @Test
    @DisplayName("구독 키로 암호화한 내용을 브라우저 쪽에서 그대로 복호화할 수 있다")
    void roundTrip() throws Exception {
        KeyPair ua = WebPushCrypto.generateKeyPair();
        byte[] auth = WebPushCrypto.randomBytes(16);
        byte[] payload = "{\"body\":\"회의가 30분 뒤에 시작합니다.\"}".getBytes(StandardCharsets.UTF_8);

        byte[] body = WebPushCrypto.encrypt(payload, WebPushCrypto.encodePublic((ECPublicKey) ua.getPublic()), auth);

        assertThat(ByteBuffer.wrap(body, 16, 4).getInt()).isEqualTo(4096);
        assertThat(body[20]).isEqualTo((byte) 65);
        assertThat(decrypt(body, ua, auth)).isEqualTo(payload);
    }

    @Test
    @DisplayName("키를 base64url 로 바꿨다 되돌려도 같다")
    void keyEncoding() {
        KeyPair pair = WebPushCrypto.generateKeyPair();
        byte[] pub = WebPushCrypto.encodePublic((ECPublicKey) pair.getPublic());
        byte[] priv = WebPushCrypto.encodePrivate((ECPrivateKey) pair.getPrivate());
        assertThat(pub).hasSize(65);
        assertThat(priv).hasSize(32);
        assertThat(WebPushCrypto.encodePublic(WebPushCrypto.decodePublic(WebPushCrypto.unb64(WebPushCrypto.b64(pub)))))
                .isEqualTo(pub);
        assertThat(WebPushCrypto.decodePrivate(priv).getS()).isEqualTo(((ECPrivateKey) pair.getPrivate()).getS());
    }

    @Test
    @DisplayName("VAPID 헤더의 JWT 서명을 공개키로 검증할 수 있다")
    void vapidSignature() throws Exception {
        KeyPair pair = WebPushCrypto.generateKeyPair();
        byte[] pub = WebPushCrypto.encodePublic((ECPublicKey) pair.getPublic());

        String header = WebPushCrypto.vapidAuthorization("https://fcm.googleapis.com", "mailto:a@b.c", 1_900_000_000L,
                (ECPrivateKey) pair.getPrivate(), pub);

        assertThat(header).startsWith("vapid t=").endsWith(", k=" + WebPushCrypto.b64(pub));
        String jwt = header.substring("vapid t=".length(), header.indexOf(", k="));
        String[] parts = jwt.split("\\.");
        assertThat(new String(WebPushCrypto.unb64(parts[1]), StandardCharsets.UTF_8))
                .isEqualTo("{\"aud\":\"https://fcm.googleapis.com\",\"exp\":1900000000,\"sub\":\"mailto:a@b.c\"}");
        Signature verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(pair.getPublic());
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(verifier.verify(WebPushCrypto.unb64(parts[2]))).isTrue();
    }
}
