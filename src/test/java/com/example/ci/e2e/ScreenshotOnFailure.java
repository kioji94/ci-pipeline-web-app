package com.example.ci.e2e;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;

/**
 * Saves a PNG to target/screenshots/ when a test fails, so the pipeline can archive
 * what the browser actually showed. Runs before @AfterEach, i.e. while the browser is still open.
 */
class ScreenshotOnFailure implements AfterTestExecutionCallback {

    private static final Path OUTPUT_DIR = Path.of("target", "screenshots");

    private final Supplier<WebDriver> driver;

    ScreenshotOnFailure(Supplier<WebDriver> driver) {
        this.driver = driver;
    }

    @Override
    public void afterTestExecution(ExtensionContext context) {
        if (context.getExecutionException().isEmpty() || driver.get() == null) {
            return;
        }
        try {
            Files.createDirectories(OUTPUT_DIR);
            byte[] png = ((TakesScreenshot) driver.get()).getScreenshotAs(OutputType.BYTES);
            Files.write(OUTPUT_DIR.resolve(context.getRequiredTestMethod().getName() + ".png"), png);
        } catch (IOException | RuntimeException e) {
            System.err.println("Could not capture screenshot: " + e.getMessage());
        }
    }
}
