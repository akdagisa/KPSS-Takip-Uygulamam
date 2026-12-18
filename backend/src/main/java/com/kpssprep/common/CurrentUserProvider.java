package com.kpssprep.common;

import org.springframework.stereotype.Component;

/**
 * MVP'de tek kullanıcı var (id = 1, V1 migration ile oluşturulur).
 * Kimlik doğrulama eklendiğinde SADECE bu sınıf değişir: kullanıcı id'si SecurityContext'ten okunur.
 * Tüm servisler kullanıcıyı buradan aldığı için sorgular zaten kullanıcıya göre filtrelidir.
 */
@Component
public class CurrentUserProvider {

    public static final long DEFAULT_USER_ID = 1L;

    public long userId() {
        return DEFAULT_USER_ID;
    }
}
