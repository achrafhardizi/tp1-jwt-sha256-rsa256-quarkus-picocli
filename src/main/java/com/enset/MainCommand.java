package com.enset;

import picocli.CommandLine;

@CommandLine.Command(
        name = "jwt-cli",
        mixinStandardHelpOptions = true,
        subcommands = { SignCommand.class, VerifyCommand.class },
        description = "JWT CLI demo (HMAC & RSA)"
)

public class MainCommand implements Runnable {

    @Override
    public void run() {
        System.out.println("Use subcommands: sign | verify");
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new MainCommand()).execute(args);
        System.exit(exitCode);
    }
}
