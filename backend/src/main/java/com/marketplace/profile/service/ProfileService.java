package com.marketplace.profile.service;

import com.marketplace.common.upload.ImageFileValidator;
import com.marketplace.auth.model.User;
import com.marketplace.auth.repository.UserRepository;
import com.marketplace.auth.service.DuplicateAccountException;
import com.marketplace.auth.service.InvalidCredentialsException;
import com.marketplace.profile.model.ProfileResponse;
import com.marketplace.profile.model.ProfileUpdateRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final UserAvatarStorage avatarStorage;

    public ProfileService(UserRepository userRepository, UserAvatarStorage avatarStorage) {
        this.userRepository = userRepository;
        this.avatarStorage = avatarStorage;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(String email) {
        return toResponse(findUser(email));
    }

    @Transactional
    public ProfileResponse updateProfile(String email, ProfileUpdateRequest request) {
        User user = findUser(email);
        String fullName = request.fullName().trim();
        String phone = request.phone().trim();

        if (!phone.equals(user.getPhone()) && userRepository.existsByPhone(phone)) {
            throw new DuplicateAccountException("phone");
        }

        user.updateProfile(fullName, phone);
        return toResponse(user);
    }

    public ProfileResponse uploadAvatar(String email, MultipartFile image) {
        User user = findUser(email);
        String extension = ImageFileValidator.extensionOf(image);
        String previousAvatarUrl = user.getAvatarUrl();
        String avatarUrl = avatarStorage.store(user.getId(), image, extension);

        user.updateAvatarUrl(avatarUrl);
        try {
            userRepository.saveAndFlush(user);
        } catch (RuntimeException exception) {
            if (!avatarUrl.equals(previousAvatarUrl)) {
                avatarStorage.deleteVersion(user.getId(), avatarUrl);
            }
            throw exception;
        }

        avatarStorage.deleteOtherVersions(user.getId(), avatarUrl);
        return toResponse(user);
    }

    public ProfileResponse deleteAvatar(String email) {
        User user = findUser(email);
        user.updateAvatarUrl(null);
        userRepository.saveAndFlush(user);
        avatarStorage.deleteAllVersions(user.getId());
        return toResponse(user);
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(InvalidCredentialsException::new);
    }

    private ProfileResponse toResponse(User user) {
        return new ProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getAvatarUrl()
        );
    }
}
