package xyz.justkarabo.fragments.config;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class PasswordHashGenerator {

    public static void main(String[] args) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        String password = String.valueOf(System.console().readPassword("Enter your password: "));

        String hash = encoder.encode(password);

        System.out.println("BCrypt hash:");
        System.out.println(hash);

        System.out.println("Verification: " + encoder.matches(password, hash));
    }
}
