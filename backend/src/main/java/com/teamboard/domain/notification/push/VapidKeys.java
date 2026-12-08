package com.teamboard.domain.notification.push;

import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * VAPID 키 한 쌍. 설정(WEBPUSH_PUBLIC_KEY / WEBPUSH_PRIVATE_KEY)이 있으면 그 값을,
 * 없으면 DB(web_push_vapid_keys)에 처음 한 번 만들어 둔 키를 씁니다. 키가 바뀌면 기존 구독은 다시 받아야 합니다.
 */
@Component
public class VapidKeys {

    private static final Logger log = LoggerFactory.getLogger(VapidKeys.class);

    private final WebPushProperties properties;
    private final JdbcTemplate jdbc;
    private volatile Loaded loaded;

    record Loaded(byte[] publicKey, ECPrivateKey privateKey) {
    }

    public VapidKeys(WebPushProperties properties, JdbcTemplate jdbc) {
        this.properties = properties;
        this.jdbc = jdbc;
    }

    /** 브라우저 pushManager.subscribe 의 applicationServerKey (base64url). */
    public String publicKeyBase64() {
        return WebPushCrypto.b64(get().publicKey());
    }

    Loaded get() {
        Loaded current = loaded;
        if (current == null) {
            synchronized (this) {
                if (loaded == null) {
                    loaded = load();
                }
                current = loaded;
            }
        }
        return current;
    }

    private Loaded load() {
        if (notBlank(properties.publicKey()) && notBlank(properties.privateKey())) {
            byte[] pub = WebPushCrypto.unb64(properties.publicKey());
            WebPushCrypto.decodePublic(pub); // 형식 확인
            return new Loaded(pub, WebPushCrypto.decodePrivate(WebPushCrypto.unb64(properties.privateKey())));
        }
        List<String[]> rows = jdbc.query("select public_key, private_key from web_push_vapid_keys order by id limit 1",
                (rs, i) -> new String[] {rs.getString(1), rs.getString(2)});
        if (rows.isEmpty()) {
            KeyPair pair = WebPushCrypto.generateKeyPair();
            String pub = WebPushCrypto.b64(WebPushCrypto.encodePublic((ECPublicKey) pair.getPublic()));
            String priv = WebPushCrypto.b64(WebPushCrypto.encodePrivate((ECPrivateKey) pair.getPrivate()));
            jdbc.update("insert into web_push_vapid_keys (public_key, private_key, created_at) values (?, ?, now(6))",
                    pub, priv);
            log.info("Web Push VAPID 키를 새로 만들어 DB 에 저장했습니다. 운영에서는 WEBPUSH_PUBLIC_KEY/WEBPUSH_PRIVATE_KEY 로 고정하세요.");
            rows = jdbc.query("select public_key, private_key from web_push_vapid_keys order by id limit 1",
                    (rs, i) -> new String[] {rs.getString(1), rs.getString(2)});
        }
        String[] row = rows.getFirst();
        return new Loaded(WebPushCrypto.unb64(row[0]), WebPushCrypto.decodePrivate(WebPushCrypto.unb64(row[1])));
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
