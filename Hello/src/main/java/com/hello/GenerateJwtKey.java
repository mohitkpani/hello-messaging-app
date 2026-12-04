
package com.hello;

import java.security.SecureRandom;
import java.util.Base64;

public class GenerateJwtKey {

    public static void main(String[] args) {

        byte[] key = new byte[32];

        SecureRandom secureRandom = new SecureRandom();
        secureRandom.nextBytes(key);

        String secretKey = Base64.getEncoder().encodeToString(key);

        System.out.println("Generated JWT Secret Key:");
        System.out.println(secretKey);
    }
}
