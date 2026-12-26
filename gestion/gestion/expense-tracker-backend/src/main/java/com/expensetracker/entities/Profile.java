package com.expensetracker.entities;

import com.expensetracker.model.ProfileData;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_profile")
public class Profile {

    @Id
    private Long id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(columnDefinition = "TEXT")
    private String photo;

    protected Profile() {
    }

    public Profile(Long accountId, ProfileData data) {
        id = accountId;
        update(data);
    }

    public void update(ProfileData data) {
        name = data.name();
        email = data.email();
        currency = data.currency();
        photo = data.photo();
    }

    public ProfileData toData() {
        return new ProfileData(name, email, currency, photo);
    }
}
