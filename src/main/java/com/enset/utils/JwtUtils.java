package com.enset.utils;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class JwtUtils {

    public static class Base64Url {
        public static String encode(byte[] data) {
            String b64 = Base64.getEncoder().encodeToString(data);
            return b64.replace('+','-').replace('/','_').replaceAll("=+$","");
        }
        public static byte[] decode(String s) {
            String str = s.replace('-','+').replace('_','/');
            int pad = (4 - str.length() % 4) % 4;
            str += "=".repeat(pad);
            return Base64.getDecoder().decode(str);
        }
        public static String encodeString(String s) {
            return encode(s.getBytes(StandardCharsets.UTF_8));
        }
        public static String decodeToString(String s) {
            return new String(decode(s), StandardCharsets.UTF_8);
        }
    }

    public static String json(Map<String,Object> map) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        boolean first = true;
        for(Map.Entry<String,Object> e : map.entrySet()){
            if(!first) sb.append(",");
            first = false;
            sb.append("\"").append(e.getKey()).append("\":");
            Object v = e.getValue();
            if(v instanceof Number) sb.append(v.toString());
            else sb.append("\"").append(v.toString()).append("\"");
        }
        sb.append("}");
        return sb.toString();
    }

    public static byte[] hmacSha256(byte[] keyBytes, byte[] data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(keyBytes,"HmacSHA256"));
        return mac.doFinal(data);
    }

    public static String hmacHeader() {
        return "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    }

    private static KeyPair rsaKeyPair; // singleton for simplicity
    public static KeyPair getRsaKeyPair() throws Exception {
        if(rsaKeyPair == null){
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
            kpg.initialize(2048);
            rsaKeyPair = kpg.generateKeyPair();
        }
        return rsaKeyPair;
    }

    public static String rsaHeader() {
        return "{\"alg\":\"RS256\",\"typ\":\"JWT\"}";
    }

    public static byte[] rsaSign(PrivateKey priv, byte[] data) throws Exception {
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(priv);
        sig.update(data);
        return sig.sign();
    }

    public static boolean rsaVerify(PublicKey pub, byte[] data, byte[] sigBytes) throws Exception {
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initVerify(pub);
        sig.update(data);
        return sig.verify(sigBytes);
    }

    public static String buildHmacToken(String secret, String headerJson, String payloadJson) throws Exception {
        String signingInput = Base64Url.encodeString(headerJson) + "." + Base64Url.encodeString(payloadJson);
        byte[] sig = hmacSha256(secret.getBytes(StandardCharsets.UTF_8), signingInput.getBytes(StandardCharsets.UTF_8));
        return signingInput + "." + Base64Url.encode(sig);
    }

    public static String buildRsaToken(PrivateKey priv, String headerJson, String payloadJson) throws Exception {
        String signingInput = Base64Url.encodeString(headerJson) + "." + Base64Url.encodeString(payloadJson);
        byte[] sig = rsaSign(priv, signingInput.getBytes(StandardCharsets.UTF_8));
        return signingInput + "." + Base64Url.encode(sig);
    }

    public enum VerifyState { VALID, INVALID_SIGNATURE, EXPIRED, MALFORMED }

    public static VerifyState verifyToken(String token, String hmacSecret, PublicKey rsaPublicKey){
        try{
            String[] parts = token.split("\\.");
            if(parts.length != 3) return VerifyState.MALFORMED;
            String headerB64 = parts[0], payloadB64 = parts[1], sigB64 = parts[2];

            String headerJson = Base64Url.decodeToString(headerB64);
            String payloadJson = Base64Url.decodeToString(payloadB64);
            byte[] signature = Base64Url.decode(sigB64);

            // parse alg
            String alg = parseJsonField(headerJson, "alg");
            if(alg==null) return VerifyState.MALFORMED;

            String signingInput = headerB64 + "." + payloadB64;
            boolean sigOk;
            if(alg.equals("HS256")) {
                byte[] expected = hmacSha256(hmacSecret.getBytes(StandardCharsets.UTF_8), signingInput.getBytes(StandardCharsets.UTF_8));
                sigOk = MessageDigest.isEqual(expected, signature);
            } else if(alg.equals("RS256")) {
                if(rsaPublicKey==null) return VerifyState.INVALID_SIGNATURE;
                sigOk = rsaVerify(rsaPublicKey, signingInput.getBytes(StandardCharsets.UTF_8), signature);
            } else {
                return VerifyState.MALFORMED;
            }

            if(!sigOk) return VerifyState.INVALID_SIGNATURE;

            String expStr = parseJsonField(payloadJson, "exp");
            if(expStr!=null){
                long exp = Long.parseLong(expStr);
                long now = java.time.Instant.now().getEpochSecond();
                if(now>=exp) return VerifyState.EXPIRED;
            }

            return VerifyState.VALID;

        } catch(Exception e){
            e.printStackTrace();
            return VerifyState.MALFORMED;
        }
    }

    public static String parseJsonField(String json, String key){
        String p = "\"" + key + "\"";
        int idx = json.indexOf(p);
        if(idx<0) return null;
        int colon = json.indexOf(":", idx + p.length());
        if(colon<0) return null;
        int i = colon+1;
        while(i<json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if(i>=json.length()) return null;
        if(json.charAt(i)=='"'){
            int j = json.indexOf('"', i+1);
            if(j<0) return null;
            return json.substring(i+1, j);
        } else {
            int j = i;
            while(j<json.length() && (Character.isDigit(json.charAt(j)) || json.charAt(j)=='-')) j++;
            return json.substring(i,j);
        }
    }
}
