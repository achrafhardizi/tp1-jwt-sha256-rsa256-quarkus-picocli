# Tp1

## 🎯 **What This Project Does (High-Level Overview)**

You're building a **JWT (JSON Web Token) CLI tool** that can:

- **Sign** JWTs using either HMAC (symmetric) or RSA (asymmetric) algorithms
- **Verify** JWTs to check if they're valid, expired, or tampered with

Think of it like a command-line version of [jwt.io](https://jwt.io) - but you control it from your terminal!

---

## 📚 **Part 1: Understanding the Technologies**

### **What is Picocli?**

Picocli turns regular Java classes into command-line applications using **annotations**. Instead of manually parsing `args[]`, you annotate fields and methods, and Picocli does the heavy lifting.

**Analogy**: If Spring MVC turns classes into REST endpoints with `@RestController`, Picocli turns classes into CLI commands with `@CommandLine.Command`.

### **Why Quarkus + Picocli?**

- **Quarkus**: Provides dependency injection, configuration management, and produces native binaries (super fast startup)
- **Picocli**: Handles command-line parsing, help text generation, argument validation
- **Together**: You get a production-ready CLI with clean code organization

---

## 📂 **Part 2: Project Structure Analysis**

Your structure follows the **parent-child command pattern**:

```shell
jwt-cli                    ← Main/Parent command
├── sign                   ← Subcommand 1
└── verify                 ← Subcommand 2
```

This is like how `git` works:

- `git` (main command)
- `git commit` (subcommand)
- `git push` (subcommand)

---

## 🔍 **Part 3: Code Deep Dive**

Let me explain each file in detail:

---

### **1. MainCommand.java - The Entry Point**

```java
@CommandLine.Command(
        name = "jwt-cli",
        mixinStandardHelpOptions = true,
        subcommands = { SignCommand.class, VerifyCommand.class },
        description = "JWT CLI demo (HMAC & RSA)"
)
public class MainCommand implements Runnable {
```

**Breaking it down:**

#### **`@CommandLine.Command` Annotation**

This tells Picocli: "This class is a CLI command." The attributes configure how it behaves:

- **`name = "jwt-cli"`**: The command name users type

  ```bash
  jwt-cli sign --alg HS256  # "jwt-cli" comes from here
  ```

- **`mixinStandardHelpOptions = true`**:
  - Automatically adds `--help` and `--version` flags
  - You get help text for free! Try: `jwt-cli --help`

- **`subcommands = { SignCommand.class, VerifyCommand.class }`**:
  - Registers child commands
  - Creates the hierarchy: `jwt-cli` → `sign` / `verify`
  
- **`description`**: Shows up in help text

#### **`implements Runnable`**

- Picocli executes the `run()` method when the command is invoked
- Here, it just prints a message if you run `jwt-cli` without subcommands

#### **The `main()` Method**

```java
public static void main(String[] args) {
    int exitCode = new CommandLine(new MainCommand()).execute(args);
    System.exit(exitCode);
}
```

**What happens here:**

1. `new CommandLine(new MainCommand())` - Creates Picocli's command processor
2. `.execute(args)` - Parses arguments and runs the appropriate command
3. Returns an exit code (0 = success, non-zero = error)
4. `System.exit(exitCode)` - Properly terminates the JVM

**Key Concept**: Picocli automatically discovers subcommands and routes to them based on user input!

---

### **2. SignCommand.java - Creating JWTs**

```java
@CommandLine.Command(name = "sign", description = "Sign a JWT (HMAC or RSA)")
public class SignCommand implements Runnable {
```

This creates the `sign` subcommand. Usage: `jwt-cli sign --alg HS256`

#### **Command Options**

```java
@CommandLine.Option(names = {"--alg"}, required = true, description = "Algorithm: HS256 or RS256")
String alg;
```

**`@CommandLine.Option`** - Defines a command-line flag/option:

- `names = {"--alg"}`: The flag name (can have multiple aliases like `{"-a", "--algorithm"}`)
- `required = true`: User **must** provide this or Picocli throws an error
- `description`: Shows in help text
- Picocli automatically **injects** the value into the `alg` field!

```java
@CommandLine.Option(names = {"--secret"}, description = "Secret key for HMAC")
String secret = "my-secret";
```

- No `required = true` → optional
- Has a **default value** (`"my-secret"`)

#### **The `run()` Method - Business Logic**

```java
public void run() {
    try {
        long iat = Instant.now().getEpochSecond();  // "issued at" timestamp
        long exp = iat + 300;                        // expires in 300 seconds (5 min)
```

**JWT Claims Being Created:**

- `iat` (issued at): Current Unix timestamp
- `exp` (expiration): 5 minutes from now
- `sub` (subject): "ahmed" (user identifier)
- `role`: "admin" (custom claim)

```java
Map<String,Object> payload = new LinkedHashMap<>();
payload.put("sub","ahmed");
payload.put("role","admin");
payload.put("iat", iat);
payload.put("exp", exp);
```

**Why LinkedHashMap?** Preserves insertion order for consistent output.

#### **Algorithm Branching**

```java
if (alg.equalsIgnoreCase("HS256")) {
    token = JwtUtils.buildHmacToken(secret, JwtUtils.hmacHeader(), JwtUtils.json(payload));
} else if (alg.equalsIgnoreCase("RS256")) {
    token = JwtUtils.buildRsaToken(JwtUtils.getRsaKeyPair().getPrivate(),
            JwtUtils.rsaHeader(), JwtUtils.json(payload));
}
```

**Two JWT signing methods:**

1. **HS256 (HMAC)**: Symmetric - same secret for signing & verifying
2. **RS256 (RSA)**: Asymmetric - private key signs, public key verifies

---

### **3. VerifyCommand.java - Validating JWTs**

```java
@CommandLine.Parameters(index = "0", description = "JWT token to verify")
String token;
```

**`@CommandLine.Parameters`** - Positional arguments (not flags):

- `index = "0"`: First argument after the command
- Usage: `jwt-cli verify <TOKEN_HERE>`
- Different from `@Option` which uses `--flag`

```java
public void run() {
    var keyPair = JwtUtils.getRsaKeyPair();  // Get the RSA key pair
    var state = JwtUtils.verifyToken(token, secret, keyPair.getPublic());
    System.out.println("Verification result: " + state);
}
```

Calls the verification logic and reports the state (VALID, EXPIRED, INVALID_SIGNATURE, MALFORMED).

---

### **4. JwtUtils.java - The Crypto Engine**

This is **not** Quarkus/Picocli specific - it's pure Java crypto. But let me explain the key parts:

#### **Base64Url Encoding**

```java
public static String encode(byte[] data) {
    String b64 = Base64.getEncoder().encodeToString(data);
    return b64.replace('+','-').replace('/','_').replaceAll("=+$","");
}
```

**Why Base64URL?**

- Regular Base64 uses `+`, `/`, and `=` (padding)
- These are problematic in URLs
- JWT standard requires **Base64URL**: Replace `+` with `-`, `/` with `_`, remove padding

#### **Manual JSON Building**

```java
public static String json(Map<String,Object> map) {
    StringBuilder sb = new StringBuilder();
    sb.append("{");
    // ... builds JSON string manually
}
```

**Why not use a library like Jackson?**

- Keeps dependencies minimal
- For simple key-value pairs, it's sufficient
- In production, you'd use a proper JSON library

#### **HMAC Signing (Symmetric)**

```java
public static byte[] hmacSha256(byte[] keyBytes, byte[] data) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(keyBytes,"HmacSHA256"));
    return mac.doFinal(data);
}
```

**How HMAC works:**

1. Uses a **shared secret** key
2. Both sender and receiver must have the same key
3. Fast and simple
4. **Problem**: Key distribution - everyone with the key can create valid tokens

#### **RSA Signing (Asymmetric)**

```java
public static byte[] rsaSign(PrivateKey priv, byte[] data) throws Exception {
    Signature sig = Signature.getInstance("SHA256withRSA");
    sig.initSign(priv);
    sig.update(data);
    return sig.sign();
}
```

**How RSA works:**

1. **Private key** signs (only issuer has this)
2. **Public key** verifies (everyone can have this)
3. Slower than HMAC
4. **Benefit**: Can distribute public key safely - only you can create tokens

#### **Token Verification State Machine**

```java
public enum VerifyState { VALID, INVALID_SIGNATURE, EXPIRED, MALFORMED }
```

**Clean error handling** - tells you exactly what's wrong:

- `VALID`: Token is good
- `INVALID_SIGNATURE`: Token was tampered with
- `EXPIRED`: Token was valid but time passed
- `MALFORMED`: Token structure is broken

---

## 🎪 **Part 4: How It All Works Together**

### **Execution Flow:**

1. **User runs:** `jwt-cli sign --alg HS256 --secret mykey`

2. **Picocli magic:**
   - Parses arguments
   - Sees "sign" → routes to `SignCommand`
   - Injects `"HS256"` into `alg` field
   - Injects `"mykey"` into `secret` field

3. **SignCommand.run():**
   - Builds payload with claims
   - Calls `JwtUtils.buildHmacToken()`
   - Prints the JWT

4. **User copies token and runs:** `jwt-cli verify <TOKEN>`

5. **Picocli routes to VerifyCommand:**
   - Injects token into `token` field
   - Calls `JwtUtils.verifyToken()`
   - Prints result

---

## 🤔 **Quick Comprehension Check**

Before I continue, let me make sure you're following:

1. **Can you explain what happens when you run `jwt-cli sign --alg RS256` in your own words?**

2. **What's the difference between `@CommandLine.Option` and `@CommandLine.Parameters`?**

3. **Why would you choose RS256 over HS256 in a real application?**

Take your time - answer these mentally or out loud, and let me know if anything needs clarification! Then I'll move on to:

- **Where Quarkus comes in** (we haven't seen Quarkus-specific code yet!)
- **How to build and run this**
- **Missing pieces** (the `application.properties` file)
- **How to make this a native binary**
