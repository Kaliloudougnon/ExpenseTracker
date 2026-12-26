package com.expensetracker.services.impl;

import com.expensetracker.entities.Profile;
import com.expensetracker.entities.AccountUser;
import com.expensetracker.repository.AccountUserRepository;
import com.expensetracker.model.ProfileData;
import com.expensetracker.repository.ProfileRepository;
import com.expensetracker.services.ProfileService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Iterator;

@Service
@Transactional
public class ProfileServiceImpl implements ProfileService {

    private final ProfileRepository repository;
    private final AccountUserRepository users;

    public ProfileServiceImpl(ProfileRepository repository, AccountUserRepository users) {
        this.repository = repository;
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileData get() {
        return repository.findById(currentAccount().getId())
                .map(Profile::toData)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucun profil enregistre."));
    }

    @Override
    public ProfileData save(ProfileData data) {
        validatePhoto(data.photo());
        Long accountId = currentAccount().getId();
        Profile profile = repository.findById(accountId).orElseGet(() -> new Profile(accountId, data));
        profile.update(data);
        return repository.save(profile).toData();
    }

    private void validatePhoto(String photo) {
        if (photo == null) return;
        String png = "data:image/png;base64,";
        String jpeg = "data:image/jpeg;base64,";
        String expectedFormat = photo.startsWith(png) ? "png" : photo.startsWith(jpeg) ? "jpeg" : null;
        if (expectedFormat == null) throw invalidPhoto();
        try {
            byte[] bytes = Base64.getDecoder().decode(photo.substring(expectedFormat.equals("png") ? png.length() : jpeg.length()));
            if (bytes.length == 0 || bytes.length > 512 * 1024) throw invalidPhoto();
            try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                if (stream == null) throw invalidPhoto();
                Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
                if (!readers.hasNext()) throw invalidPhoto();
                ImageReader reader = readers.next();
                try {
                    reader.setInput(stream);
                    if (!reader.getFormatName().equalsIgnoreCase(expectedFormat)
                            || reader.getWidth(0) > 4096 || reader.getHeight(0) > 4096
                            || reader.read(0) == null) throw invalidPhoto();
                } finally {
                    reader.dispose();
                }
            }
        } catch (IllegalArgumentException | IOException ex) {
            throw invalidPhoto();
        }
    }

    private ResponseStatusException invalidPhoto() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo invalide (JPEG ou PNG, 512 Ko et 4096 x 4096 pixels maximum).");
    }

    private AccountUser currentAccount() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return users.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
}
