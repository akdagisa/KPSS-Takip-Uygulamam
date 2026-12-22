package com.kpssprep.auth;

import java.io.Serializable;
import java.security.Principal;

/**
 * Giriş yapmış kullanıcı. Oturumla birlikte veritabanına yazıldığı için Serializable;
 * şifre özeti bilerek burada YOK.
 */
public record AppUser(long id, String username) implements Principal, Serializable {

    @Override
    public String getName() {
        return username;
    }
}
