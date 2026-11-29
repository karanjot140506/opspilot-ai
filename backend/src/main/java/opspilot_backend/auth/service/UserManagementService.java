
package opspilot_backend.auth.service;

import opspilot_backend.auth.dto.UpdateRoleRequest;
import opspilot_backend.auth.dto.UpdateUserStatusRequest;
import opspilot_backend.auth.dto.UserResponse;
import opspilot_backend.auth.entity.User;
import opspilot_backend.auth.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class UserManagementService {

    private final UserRepository userRepository;

    public UserManagementService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(this::toUserResponse)
                .toList();
    }

    public UserResponse getUserById(Long id) {
        User user = findUser(id);
        return toUserResponse(user);
    }

    @Transactional
    public UserResponse updateUserRole(
            Long id,
            UpdateRoleRequest request,
            String currentAdminEmail) {

        User user = findUser(id);

        if (user.getEmail().equalsIgnoreCase(currentAdminEmail)
                && !"ADMIN".equals(request.role())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot remove your own ADMIN role"
            );
        }

        if ("ADMIN".equals(user.getRole())
                && !"ADMIN".equals(request.role())
                && isLastActiveAdmin(user)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot remove the last active ADMIN"
            );
        }

        user.setRole(request.role());

        return toUserResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUserStatus(
            Long id,
            UpdateUserStatusRequest request,
            String currentAdminEmail) {

        User user = findUser(id);

        if (user.getEmail().equalsIgnoreCase(currentAdminEmail)
                && !request.enabled()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot disable your own account"
            );
        }

        if ("ADMIN".equals(user.getRole())
                && !request.enabled()
                && user.isEnabled()
                && isLastActiveAdmin(user)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot disable the last active ADMIN"
            );
        }

        user.setEnabled(request.enabled());

        return toUserResponse(userRepository.save(user));
    }

    @Transactional
    public void deleteUser(Long id, String currentAdminEmail) {

        User user = findUser(id);

        if (user.getEmail().equalsIgnoreCase(currentAdminEmail)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot delete your own account"
            );
        }

        if ("ADMIN".equals(user.getRole())
                && user.isEnabled()
                && isLastActiveAdmin(user)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot delete the last active ADMIN"
            );
        }

        userRepository.delete(user);
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );
    }

    private boolean isLastActiveAdmin(User targetUser) {
        long activeAdminCount = userRepository.findAll()
                .stream()
                .filter(user -> "ADMIN".equals(user.getRole()))
                .filter(User::isEnabled)
                .count();

        return activeAdminCount <= 1
                && targetUser.isEnabled()
                && "ADMIN".equals(targetUser.getRole());
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isEnabled(),
                user.getCreatedAt()
        );
    }
}

