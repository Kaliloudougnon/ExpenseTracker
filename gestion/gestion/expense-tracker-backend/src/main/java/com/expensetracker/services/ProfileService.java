package com.expensetracker.services;

import com.expensetracker.model.ProfileData;

public interface ProfileService {

    ProfileData get();

    ProfileData save(ProfileData data);
}
