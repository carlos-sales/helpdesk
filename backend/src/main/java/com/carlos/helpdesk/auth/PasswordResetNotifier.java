package com.carlos.helpdesk.auth;

public interface PasswordResetNotifier {
    void sendResetLink(String to, String name, String link);
}
