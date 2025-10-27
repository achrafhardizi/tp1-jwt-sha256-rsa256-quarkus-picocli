# 🚀 **Mastering Quarkus + Picocli: Complete Guide**

Excellent! Let's go deep. I'll teach you from fundamentals to advanced patterns, following official documentation and best practices.

---

## 📖 **Part 1: Picocli Mastery**

### **1.1 Core Concepts - The Annotation-Driven Model**

Picocli uses annotations to transform POJOs into CLI commands. Think of it as "declarative CLI programming."

#### **The Three Types of Input**

```java
// 1. OPTIONS - Named parameters (flags)
@CommandLine.Option(names = {"-u", "--user"}, description = "Username")
String username;

// 2. PARAMETERS - Positional arguments
@CommandLine.Parameters(index = "0", description = "Input file")
File inputFile;

// 3. SUBCOMMANDS - Nested commands
@CommandLine.Command(subcommands = {AddCommand.class, RemoveCommand.class})
class ParentCommand {}
```

**When to use which?**

- **Options**: Optional or named configuration (`--verbose`, `--output file.txt`)
- **Parameters**: Required inputs in a specific order (`git commit <message>`)
- **Subcommands**: Grouping related operations (`docker container ls`, `docker image build`)

---

### **1.2 Advanced Picocli Patterns**

#### **Pattern 1: Interactive Options with Prompts**

```java
@CommandLine.Command(name = "login")
class LoginCommand implements Runnable {
    
    @CommandLine.Option(names = {"-u", "--user"}, 
                        description = "Username", 
                        required = true,
                        interactive = true)  // Prompts if not provided
    String username;
    
    @CommandLine.Option(names = {"-p", "--password"}, 
                        description = "Password",
                        interactive = true,
                        arity = "0..1",  // Optional value
                        prompt = "Enter password: ")
    char[] password;  // Use char[] for passwords (security best practice)
    
    @Override
    public void run() {
        System.out.println("Logging in as: " + username);
        // Clear password from memory after use
        Arrays.fill(password, ' ');
    }
}
```

**Key Features:**

- `interactive = true`: Prompts user if flag not provided
- `arity = "0..1"`: Flag can appear without a value
- Using `char[]` for passwords (can be cleared from memory)

---

#### **Pattern 2: Type Conversion & Validation**

```java
@CommandLine.Command(name = "schedule")
class ScheduleCommand implements Runnable {
    
    // Custom type converter
    @CommandLine.Option(names = "--date", 
                        converter = DateConverter.class,
                        description = "Date in ISO format")
    LocalDate date;
    
    // Built-in range validation
    @CommandLine.Option(names = "--priority",
                        description = "Priority: ${COMPLETION-CANDIDATES}")
    @CommandLine.Parameters(arity = "1")
    Priority priority;  // Enum - automatically validated!
    
    // Regex validation
    @CommandLine.Option(names = "--email",
                        description = "Email address")
    @CommandLine.Parameters(pattern = "^[\\w-\\.]+@([\\w-]+\\.)+[\\w-]{2,4}$",
                          patternSynopsis = "valid email")
    String email;
    
    @Override
    public void run() {
        System.out.printf("Scheduled for %s, priority: %s%n", date, priority);
    }
}

// Custom converter
class DateConverter implements CommandLine.ITypeConverter<LocalDate> {
    @Override
    public LocalDate convert(String value) {
        return LocalDate.parse(value, DateTimeFormatter.ISO_DATE);
    }
}

enum Priority { LOW, MEDIUM, HIGH, CRITICAL }
```

**What's happening:**

- **Type converters**: Transform string input to complex types
- **Enum validation**: Picocli auto-validates against enum values
- **Regex patterns**: Built-in validation with custom error messages
- `${COMPLETION-CANDIDATES}`: Auto-generates help text from enum values

---

#### **Pattern 3: Multiple Values & Collections**

```java
@CommandLine.Command(name = "deploy")
class DeployCommand implements Runnable {
    
    // Multiple values - can specify flag multiple times
    @CommandLine.Option(names = "--env",
                        description = "Environment variables (repeatable)")
    List<String> envVars = new ArrayList<>();
    // Usage: --env KEY1=VAL1 --env KEY2=VAL2
    
    // Split values by comma
    @CommandLine.Option(names = "--tags",
                        split = ",",
                        description = "Comma-separated tags")
    Set<String> tags;
    // Usage: --tags prod,web,frontend
    
    // Map type
    @CommandLine.Option(names = "-D",
                        description = "System properties")
    Map<String, String> properties;
    // Usage: -Dkey1=value1 -Dkey2=value2
    
    // Variable arity (1 or more)
    @CommandLine.Parameters(arity = "1..*",
                           description = "Files to deploy")
    List<Path> files;
    
    @Override
    public void run() {
        System.out.println("Environment: " + envVars);
        System.out.println("Tags: " + tags);
        System.out.println("Properties: " + properties);
        System.out.println("Files: " + files);
    }
}
```

**Collection Magic:**

- **List**: Preserves order, allows duplicates
- **Set**: Removes duplicates automatically
- **Map**: Key-value pairs
- `split = ","`: Single flag with comma-separated values
- `arity = "1..*"`: At least one value required

---

#### **Pattern 4: Conditional & Dependent Options**

```java
@CommandLine.Command(name = "backup")
class BackupCommand implements Runnable {
    
    // Mutually exclusive options
    @CommandLine.ArgGroup(exclusive = true, multiplicity = "1")
    Destination destination;
    
    static class Destination {
        @CommandLine.Option(names = "--s3", description = "Backup to S3")
        boolean s3;
        
        @CommandLine.Option(names = "--local", description = "Backup locally")
        String localPath;
        
        @CommandLine.Option(names = "--ftp", description = "Backup via FTP")
        String ftpServer;
    }
    
    // Dependent options (requires --s3 to be set)
    @CommandLine.Option(names = "--bucket",
                        required = false,
                        description = "S3 bucket (required if --s3)")
    String bucket;
    
    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;  // Access to command metadata
    
    @Override
    public void run() {
        // Manual validation for dependent options
        if (destination.s3 && bucket == null) {
            throw new CommandLine.ParameterException(spec.commandLine(),
                "Missing required option '--bucket' when using --s3");
        }
        
        if (destination.s3) {
            System.out.println("Backing up to S3 bucket: " + bucket);
        } else if (destination.localPath != null) {
            System.out.println("Backing up to: " + destination.localPath);
        }
    }
}
```

**Advanced Validation:**

- `@ArgGroup(exclusive = true)`: Only ONE option from the group can be used
- `multiplicity = "1"`: Exactly one must be chosen
- `@CommandLine.Spec`: Inject command metadata for custom validation

---

#### **Pattern 5: Dynamic Completion & Help**

```java
@CommandLine.Command(name = "connect",
                     header = "Database Connection Tool",
                     description = "Connect to various databases",
                     footer = "Copyright (c) 2025",
                     synopsisHeading = "Usage:%n",
                     customSynopsis = {
                         "  connect -h <host> -p <port> -d <database>",
                         "  connect --config <file>"
                     })
class ConnectCommand implements Runnable {
    
    // Dynamic completion candidates
    @CommandLine.Option(names = "--db-type",
                        completionCandidates = DatabaseTypeProvider.class,
                        description = "Database type: ${COMPLETION-CANDIDATES}")
    String dbType;
    
    @CommandLine.Option(names = {"-v", "--verbose"},
                        description = "Verbose mode. Multiple -v options increase verbosity.")
    boolean[] verbose = new boolean[0];  // Can count occurrences!
    
    @Override
    public void run() {
        int verbosity = verbose.length;
        System.out.println("Verbosity level: " + verbosity);
        System.out.println("Connecting to " + dbType);
    }
}

// Dynamic completion
class DatabaseTypeProvider extends ArrayList<String> {
    DatabaseTypeProvider() {
        super(Arrays.asList("postgresql", "mysql", "oracle", "mongodb"));
    }
}
```

**Help Customization:**

- `header/footer`: Add branding
- `customSynopsis`: Override default usage text
- `completionCandidates`: Dynamic values for bash completion
- Boolean arrays: Count flag occurrences (`-vvv` = 3)

---

#### **Pattern 6: Exception Handling & Exit Codes**

```java
@CommandLine.Command(name = "process")
class ProcessCommand implements Callable<Integer> {  // Note: Callable<Integer>
    
    @CommandLine.Option(names = "--file", required = true)
    File file;
    
    @Override
    public Integer call() throws Exception {  // Can throw exceptions
        if (!file.exists()) {
            System.err.println("File not found: " + file);
            return 1;  // Error exit code
        }
        
        if (!file.canRead()) {
            System.err.println("Cannot read file: " + file);
            return 2;  // Different error code
        }
        
        try {
            // Process file...
            return 0;  // Success
        } catch (IOException e) {
            System.err.println("Error processing: " + e.getMessage());
            return 3;
        }
    }
}

// In main
public static void main(String[] args) {
    int exitCode = new CommandLine(new ProcessCommand())
        .setExecutionExceptionHandler((ex, cmd, parseResult) -> {
            cmd.getErr().println(cmd.getColorScheme().errorText(ex.getMessage()));
            ex.printStackTrace(cmd.getErr());
            return cmd.getExitCodeExceptionMapper() != null
                ? cmd.getExitCodeExceptionMapper().getExitCode(ex)
                : cmd.getCommandSpec().exitCodeOnExecutionException();
        })
        .execute(args);
    System.exit(exitCode);
}
```

**Exit Code Strategy:**

- Use `Callable<Integer>` instead of `Runnable` to return exit codes
- Different exit codes for different error scenarios
- Custom exception handlers for graceful error reporting

---

### **1.3 Picocli Best Practices**

#### ✅ **DO:**

1. **Use enums for fixed choices** - Gets validation for free
2. **Provide good descriptions** - Users rely on `--help`
3. **Set default values** - Makes commands easier to use
4. **Use short and long option names** - `-v` and `--verbose`
5. **Group related options** - Use `@ArgGroup`
6. **Validate early** - Fail fast with clear messages

#### ❌ **DON'T:**

1. **Don't use `String` for passwords** - Use `char[]`
2. **Don't skip descriptions** - Undocumented options are frustrating
3. **Don't make everything `required = true`** - Provide sensible defaults
4. **Don't swallow exceptions** - Propagate with meaningful messages
5. **Don't parse JSON/XML in main** - Use converters

---

## 🔥 **Part 2: Quarkus Mastery**

Now let's see how Quarkus supercharges your Picocli application!

### **2.1 Why Quarkus for CLI Apps?**

**Quarkus Benefits:**

1. **Native Compilation**: Compile to native binary (no JVM needed!)
2. **Dependency Injection**: Clean, testable code
3. **Configuration Management**: Externalized config
4. **Extensions**: Database, REST clients, etc.
5. **Fast Startup**: ~0.01s startup time (native)

---

### **2.2 Quarkus + Picocli Integration**

To make your project truly leverage Quarkus, you need the Quarkus Picocli extension.

#### **Step 1: Add Dependency**

```xml
<!-- pom.xml -->
<dependency>
    <groupId>io.quarkus</groupId>
    <artifactId>quarkus-picocli</artifactId>
</dependency>
```

#### **Step 2: Inject Services into Commands**

```java
package com.enset;

import picocli.CommandLine;
import jakarta.inject.Inject;
import io.quarkus.picocli.runtime.annotations.TopCommand;

@TopCommand  // Marks this as the entry point
@CommandLine.Command(
    name = "jwt-cli",
    mixinStandardHelpOptions = true,
    subcommands = {SignCommand.class, VerifyCommand.class}
)
public class MainCommand implements Runnable {
    
    @Override
    public void run() {
        System.out.println("Use subcommands: sign | verify");
    }
}
```

**Key Changes:**

- `@TopCommand`: Quarkus annotation for the main command
- Remove `main()` method - Quarkus handles it!
- Can now use `@Inject` in commands

---

#### **Step 3: Dependency Injection in Action**

```java
package com.enset;

import picocli.CommandLine;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@CommandLine.Command(name = "sign", description = "Sign a JWT")
public class SignCommand implements Runnable {
    
    // Inject configuration
    @ConfigProperty(name = "jwt.default.secret", defaultValue = "my-secret")
    String defaultSecret;
    
    @ConfigProperty(name = "jwt.token.expiry", defaultValue = "300")
    int expirySeconds;
    
    // Inject a service
    @Inject
    JwtService jwtService;
    
    @CommandLine.Option(names = {"--alg"}, required = true)
    String alg;
    
    @CommandLine.Option(names = {"--secret"})
    String secret;
    
    @Override
    public void run() {
        String actualSecret = secret != null ? secret : defaultSecret;
        
        String token = jwtService.createToken(alg, actualSecret, expirySeconds);
        System.out.println("Token: " + token);
    }
}
```

**What's New:**

- `@ConfigProperty`: Inject values from `application.properties`
- `@Inject`: Dependency injection for services
- Separation of concerns: Commands orchestrate, services implement logic

---

### **2.3 Creating Services (Business Logic Layer)**

```java
package com.enset.service;

import jakarta.enterprise.context.ApplicationScoped;
import com.enset.utils.JwtUtils;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@ApplicationScoped  // Singleton managed by Quarkus
public class JwtService {
    
    public String createToken(String algorithm, String secret, int expirySeconds) {
        try {
            long iat = Instant.now().getEpochSecond();
            long exp = iat + expirySeconds;
            
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", "ahmed");
            payload.put("role", "admin");
            payload.put("iat", iat);
            payload.put("exp", exp);
            
            if (algorithm.equalsIgnoreCase("HS256")) {
                return JwtUtils.buildHmacToken(secret, 
                    JwtUtils.hmacHeader(), 
                    JwtUtils.json(payload));
            } else if (algorithm.equalsIgnoreCase("RS256")) {
                return JwtUtils.buildRsaToken(
                    JwtUtils.getRsaKeyPair().getPrivate(),
                    JwtUtils.rsaHeader(), 
                    JwtUtils.json(payload));
            } else {
                throw new IllegalArgumentException("Unsupported algorithm: " + algorithm);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to create token", e);
        }
    }
    
    public JwtUtils.VerifyState verifyToken(String token, String secret) {
        try {
            var keyPair = JwtUtils.getRsaKeyPair();
            return JwtUtils.verifyToken(token, secret, keyPair.getPublic());
        } catch (Exception e) {
            return JwtUtils.VerifyState.MALFORMED;
        }
    }
}
```

**Benefits:**

- **Testable**: Mock `JwtService` in tests
- **Reusable**: Multiple commands can use the same service
- **Clean**: Commands stay thin, services contain logic

---

### **2.4 Configuration Management**

```properties
# src/main/resources/application.properties

# JWT Configuration
jwt.default.secret=super-secret-key-change-in-production
jwt.token.expiry=3600
jwt.rsa.key.size=2048

# Application
quarkus.banner.enabled=false
quarkus.log.level=INFO
quarkus.log.console.format=%d{HH:mm:ss} %-5p [%c{2.}] %s%e%n

# Native build optimization
quarkus.native.additional-build-args=--initialize-at-run-time=com.enset.utils.JwtUtils
```

**Configuration Profiles:**

```properties
# Default
jwt.default.secret=dev-secret

# Production profile
%prod.jwt.default.secret=${JWT_SECRET:production-secret}
%prod.quarkus.log.level=WARN

# Test profile
%test.jwt.default.secret=test-secret
```

**Usage:**

```bash
# Run with production profile
java -jar app.jar -Dquarkus.profile=prod sign --alg HS256

# Or via environment
export QUARKUS_PROFILE=prod
```

---

### **2.5 Advanced: Database Integration**

Let's say you want to store JWT tokens in a database:

#### **Add Dependencies:**

```xml
<dependency>
    <groupId>io.quarkus</groupId>
    <artifactId>quarkus-hibernate-orm-panache</artifactId>
</dependency>
<dependency>
    <groupId>io.quarkus</groupId>
    <artifactId>quarkus-jdbc-postgresql</artifactId>
</dependency>
```

#### **Entity:**

```java
package com.enset.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Entity;
import java.time.Instant;

@Entity
public class TokenRecord extends PanacheEntity {
    public String token;
    public String algorithm;
    public String subject;
    public Instant issuedAt;
    public Instant expiresAt;
    public boolean revoked;
    
    // Panache provides CRUD methods automatically!
    public static TokenRecord findByToken(String token) {
        return find("token", token).firstResult();
    }
    
    public static List<TokenRecord> findActive() {
        return list("revoked = false and expiresAt > ?1", Instant.now());
    }
}
```

#### **Service with Transaction:**

```java
@ApplicationScoped
public class TokenService {
    
    @Inject
    JwtService jwtService;
    
    @Transactional  // Automatic transaction management
    public String createAndStoreToken(String alg, String secret, int expiry) {
        String token = jwtService.createToken(alg, secret, expiry);
        
        TokenRecord record = new TokenRecord();
        record.token = token;
        record.algorithm = alg;
        record.subject = "ahmed";
        record.issuedAt = Instant.now();
        record.expiresAt = record.issuedAt.plusSeconds(expiry);
        record.revoked = false;
        
        record.persist();  // Panache magic!
        
        return token;
    }
    
    @Transactional
    public void revokeToken(String token) {
        TokenRecord record = TokenRecord.findByToken(token);
        if (record != null) {
            record.revoked = true;
        }
    }
}
```

#### **Command:**

```java
@CommandLine.Command(name = "revoke", description = "Revoke a token")
public class RevokeCommand implements Runnable {
    
    @Inject
    TokenService tokenService;
    
    @CommandLine.Parameters(index = "0", description = "Token to revoke")
    String token;
    
    @Override
    public void run() {
        tokenService.revokeToken(token);
        System.out.println("Token revoked successfully");
    }
}
```

**Configuration:**

```properties
# Database
quarkus.datasource.db-kind=postgresql
quarkus.datasource.username=postgres
quarkus.datasource.password=secret
quarkus.datasource.jdbc.url=jdbc:postgresql://localhost:5432/jwtdb

# Hibernate
quarkus.hibernate-orm.database.generation=update
quarkus.hibernate-orm.log.sql=true
```

---

### **2.6 Building & Running**

#### **Development Mode (Hot Reload):**

```bash
./mvnw quarkus:dev

# Test command
java -jar target/quarkus-app/quarkus-run.jar sign --alg HS256
```

#### **JVM Mode:**

```bash
./mvnw clean package
java -jar target/quarkus-app/quarkus-run.jar --help
```

#### **Native Binary (The Holy Grail!):**

```bash
./mvnw package -Dnative

# Creates a standalone binary
./target/jwt-cli-1.0.0-runner sign --alg HS256

# Check startup time
time ./target/jwt-cli-1.0.0-runner --help
# Output: 0.008s (8 milliseconds!)
```

**Native Build Requirements:**

- GraalVM installed
- Or use Docker: `./mvnw package -Dnative -Dquarkus.native.container-build=true`

---

### **2.7 Testing**

```java
package com.enset;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.main.Launch;
import io.quarkus.test.junit.main.LaunchResult;
import io.quarkus.test.junit.main.QuarkusMainLauncher;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
public class JwtCliTest {
    
    @Test
    @Launch({"sign", "--alg", "HS256"})
    public void testSignCommand(LaunchResult result) {
        assertThat(result.exitCode()).isEqualTo(0);
        assertThat(result.getOutput()).contains("Token (HS256):");
    }
    
    @Test
    @Launch({"--help"})
    public void testHelp(LaunchResult result) {
        assertThat(result.exitCode()).isEqualTo(0);
        assertThat(result.getOutput()).contains("Usage:");
    }
    
    @Test
    @Launch({"verify", "invalid.token.here"})
    public void testInvalidToken(LaunchResult result) {
        assertThat(result.getOutput()).contains("MALFORMED");
    }
}
```
