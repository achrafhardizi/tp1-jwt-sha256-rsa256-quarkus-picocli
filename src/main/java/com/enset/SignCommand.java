package com.enset;

import picocli.CommandLine;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import com.enset.utils.JwtUtils;

@CommandLine.Command(name = "sign", description = "Sign a JWT (HMAC or RSA)")
public class SignCommand implements Runnable {

    @CommandLine.Option(names = {"--alg"}, required = true, description = "Algorithm: HS256 or RS256")
    String alg;

    @CommandLine.Option(names = {"--secret"}, description = "Secret key for HMAC")
    String secret = "my-secret";

    @Override
    public void run() {
        try {
            long iat = Instant.now().getEpochSecond();
            long exp = iat + 300;
            Map<String,Object> payload = new LinkedHashMap<>();
            payload.put("sub","ahmed");
            payload.put("role","admin");
            payload.put("iat", iat);
            payload.put("exp", exp);

            String token;
            if (alg.equalsIgnoreCase("HS256")) {
                token = JwtUtils.buildHmacToken(secret, JwtUtils.hmacHeader(), JwtUtils.json(payload));
            } else if (alg.equalsIgnoreCase("RS256")) {
                token = JwtUtils.buildRsaToken(JwtUtils.getRsaKeyPair().getPrivate(),
                        JwtUtils.rsaHeader(), JwtUtils.json(payload));
            } else {
                System.err.println("Unsupported alg");
                return;
            }

            System.out.println("Token (" + alg + "):\n" + token);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}