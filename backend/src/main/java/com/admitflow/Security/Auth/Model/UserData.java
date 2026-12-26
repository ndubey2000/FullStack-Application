package com.admitflow.Security.Auth.Model;

import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class UserData implements UserDetails {

    private final Users user;

    public UserData(Users user) {
        this.user = user;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Role role = user.getRole();
        if (role == null) {
            return List.of();
        }
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public @Nullable String getPassword() {
        return user.getPasswordHash();
    }

    @Override
    public String getUsername() {
        return user.getEmail();
    }

    public @Nullable Long getUserId() {
        return user.getUserId();
    }

    public @Nullable Long getInstitutionId() {
        return user.getInstitutionId();
    }

    public Role getRole() {
        return user.getRole();
    }
}