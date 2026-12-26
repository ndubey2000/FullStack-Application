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
    public UserDetailServiceImpl(UserRepo db){
        this.db=db;
    }
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Users user = db.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("User Not found"));
        return new UserData(user);
    }
}
