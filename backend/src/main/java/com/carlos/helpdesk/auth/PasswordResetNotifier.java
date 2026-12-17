package com.carlos.helpdesk.auth;

import com.carlos.helpdesk.user.AppUser;

public interface PasswordResetNotifier {
    void sendResetLink(AppUser user, String link);
}
