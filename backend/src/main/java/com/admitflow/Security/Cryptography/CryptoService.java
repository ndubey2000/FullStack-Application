package com.admitflow.Security.Cryptography;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Slf4j 
@Service 
public class CryptoService {
    private BCryptPasswordEncoder encoder;
    @Autowired 
    public CryptoService(BCryptPasswordEncoder encoder){
        this.encoder=encoder;
    }
    public String encodeSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not found", e);
        }
    }
    public String encodeBcrypt(String input){
        String encodedString = encoder.encode(input);
        return encodedString;
    }
    public boolean matchesBcrypt(String target, String base) {
        return encoder.matches(target, base);
    }
}
