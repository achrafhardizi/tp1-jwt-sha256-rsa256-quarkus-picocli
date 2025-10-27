package com.enset;

import com.enset.utils.JwtUtils;

import picocli.CommandLine;

@CommandLine.Command(name = "verify", description = "Verify a JWT")
public class VerifyCommand implements Runnable {

    @CommandLine.Parameters(index = "0", description = "JWT token to verify")
    String token;

    @CommandLine.Option(names = {"--secret"}, description = "Secret key for HMAC")
    String secret = "my-secret";

    @Override
    public void run() {
        try {
            var keyPair = JwtUtils.getRsaKeyPair();
            var state = JwtUtils.verifyToken(token, secret, keyPair.getPublic());
            System.out.println("Verification result: " + state);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}