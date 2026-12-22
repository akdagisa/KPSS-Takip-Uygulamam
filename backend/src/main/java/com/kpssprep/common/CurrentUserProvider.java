package com.kpssprep.common;

import com.kpssprep.auth.AppUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Tüm servisler kullanıcıyı buradan alır; sorgular bu yüzden kullanıcıya göre filtrelidir.
 * Web isteklerinde giriş yapan kullanıcı döner (girişsiz istek SecurityConfig'i zaten geçemez).
 * Giriş bilgisi olmayan yer yalnızca arka plan işleridir (günlük otomatik yedek): orada uygulamanın sahibi, id = 1.
 */
@Component
public class CurrentUserProvider {

    /** Uygulamanın sahibi: V1'in oluşturduğu ilk hesap. Davet ve kullanıcı yönetimi yalnızca ondadır. */
    public static final long DEFAULT_USER_ID = 1L;

    public long userId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof AppUser user ? user.id() : DEFAULT_USER_ID;
    }

    public boolean isOwner() {
        return userId() == DEFAULT_USER_ID;
    }

    public void requireOwner() {
        if (!isOwner()) throw new ForbiddenException("Bu işlemi yalnızca uygulamanın sahibi yapabilir.");
    }
}
