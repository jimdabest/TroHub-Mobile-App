package me.ihqqq.trohub.service;

import me.ihqqq.trohub.entity.User;
import me.ihqqq.trohub.enums.Role;
import me.ihqqq.trohub.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminPasswordResetService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String targetUsername;

    public AdminPasswordResetService(UserRepository userRepository,
                                     PasswordEncoder passwordEncoder,
                                     @Value("${app.admin.username:admin}") String targetUsername) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.targetUsername = targetUsername;
    }

    public String targetUsername() {
        return targetUsername;
    }

    @Transactional
    public void resetPassword(String newPassword) {
        User user = userRepository.findByUsername(targetUsername)
                .orElseThrow(() -> new IllegalStateException("Tài khoản mục tiêu không tồn tại."));

        if (user.getRole() != Role.ADMIN) {
            throw new IllegalStateException("Tài khoản mục tiêu không có role ADMIN.");
        }

        String passwordHash = passwordEncoder.encode(newPassword);
        int updatedRows = userRepository.updatePasswordForRole(
                targetUsername,
                Role.ADMIN,
                passwordHash);

        if (updatedRows != 1) {
            throw new IllegalStateException("Không thể xác nhận cập nhật chính xác một tài khoản.");
        }
    }
}