package com.kpssprep.auth;

import com.kpssprep.common.CurrentUserProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Ayarlar → Kullanıcılar. Buradaki her işlem yalnızca uygulamanın sahibine açıktır. */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final AccountService accounts;
    private final CurrentUserProvider currentUser;

    public UserController(AccountService accounts, CurrentUserProvider currentUser) {
        this.accounts = accounts;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<AccountService.UserSummary> list() {
        currentUser.requireOwner();
        return accounts.users();
    }

    @PostMapping("/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountCodes.Issued invite() {
        currentUser.requireOwner();
        return accounts.invite();
    }

    @PostMapping("/{id}/reset-code")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountCodes.Issued resetCode(@PathVariable long id) {
        currentUser.requireOwner();
        return accounts.resetCode(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        currentUser.requireOwner();
        accounts.delete(id);
    }
}
