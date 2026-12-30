package com.admitflow.Security.Auth.Service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.admitflow.Security.Auth.Entity.Users;
import com.admitflow.Security.Auth.Model.UserData;
import com.admitflow.Security.Auth.Repo.UserRepo;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class UserDetailServiceImpl implements UserDetailsService {

    private final UserRepo db;

    @Autowired
    public UserDetailServiceImpl(UserRepo db) {
        this.db = db;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Users user = db.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User Not found"));
        return new UserData(user);
    }

    public UserDetails loadUserById(Long userId) throws UsernameNotFoundException {
        Users user = db.findById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found for id: " + userId));
        return new UserData(user);
    }

    public UserDetails loadUserByEmailAndInstitution(String email, Long institutionId)
            throws UsernameNotFoundException {
        Users user = db.findByEmailAndInstitutionId(email, institutionId)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found for email=" + email + " and institutionId=" + institutionId));
        return new UserData(user);
    }
}