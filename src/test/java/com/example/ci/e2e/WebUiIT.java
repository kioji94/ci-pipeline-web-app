package com.example.ci.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * End-to-end tests: a real Chrome (in the Selenium container) drives the deployed app.
 * Not matched by surefire (*Test); run by failsafe via: mvn verify -Pe2e
 */
class WebUiIT {

    private static final String APP_URL = System.getProperty("app.url", "http://localhost:8080");
    private static final String SELENIUM_URL = System.getProperty("selenium.url", "http://localhost:4444/wd/hub");

    private WebDriver driver;
    private WebDriverWait wait;

    @RegisterExtension
    final ScreenshotOnFailure screenshots = new ScreenshotOnFailure(() -> driver);

    @BeforeEach
    void openBrowser() throws Exception {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless=new", "--no-sandbox", "--disable-dev-shm-usage", "--window-size=1280,900");
        driver = new RemoteWebDriver(URI.create(SELENIUM_URL).toURL(), options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        driver.get(APP_URL);
    }

    @AfterEach
    void closeBrowser() {
        if (driver != null) {
            driver.quit();
        }
    }

    @Test
    void homePageShowsTitleAndHeading() {
        assertThat(driver.getTitle()).contains("Task Board");
        assertThat(driver.findElement(By.tagName("h1")).getText()).isEqualTo("Task Board");
    }

    @Test
    void buildInfoFooterShowsApplicationName() {
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.id("build-info"), "ci-web-app"));
        assertThat(driver.findElement(By.id("build-info")).getText()).contains("commit");
    }

    @Test
    void addedTaskAppearsInList() {
        String title = uniqueTitle();

        addTask(title);

        assertThat(rowFor(title).isDisplayed()).isTrue();
    }

    @Test
    void togglingATaskMarksItDone() {
        String title = uniqueTitle();
        addTask(title);

        rowFor(title).findElement(By.cssSelector("input.toggle")).click();

        wait.until(d -> rowFor(title).getAttribute("class").contains("done"));
        assertThat(rowFor(title).findElement(By.cssSelector("input.toggle")).isSelected()).isTrue();
    }

    @Test
    void deletingATaskRemovesIt() {
        String title = uniqueTitle();
        addTask(title);

        rowFor(title).findElement(By.cssSelector("button.delete")).click();

        wait.until(ExpectedConditions.invisibilityOfElementLocated(rowLocator(title)));
    }

    @Test
    void blankTaskShowsValidationError() {
        driver.findElement(By.id("add-btn")).click();

        WebElement error = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("error")));
        assertThat(error.getText()).isEqualTo("Title must not be blank");
    }

    private void addTask(String title) {
        WebElement input = driver.findElement(By.id("task-input"));
        input.clear();
        input.sendKeys(title);
        driver.findElement(By.id("add-btn")).click();
        wait.until(ExpectedConditions.presenceOfElementLocated(rowLocator(title)));
    }

    private WebElement rowFor(String title) {
        return driver.findElement(rowLocator(title));
    }

    private static By rowLocator(String title) {
        return By.xpath("//li[.//span[contains(@class,'title') and normalize-space()='" + title + "']]");
    }

    private static String uniqueTitle() {
        return "Task " + UUID.randomUUID().toString().substring(0, 8);
    }
}
