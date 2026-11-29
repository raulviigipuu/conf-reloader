package ee.viigipuu.confreloader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ee.viigipuu.confreloader.config.AppConfig;
import ee.viigipuu.confreloader.config.ConfigChangeListener;
import ee.viigipuu.confreloader.config.ConfigOps;

class AppTest {

    @Test
    void reloadReplacesRemovedKeysAndKeepsConfigOnMissingFile(@TempDir Path tempDir) throws IOException {
        Path confFile = tempDir.resolve("config.properties");
        Files.writeString(confFile, "prop-one=1\nprop-two=initial\n");

        AppConfig config = AppConfig.getInstance();
        config.initialize(confFile);
        assertEquals("1", config.getValue("prop-one"));
        assertEquals("initial", config.getValue("prop-two"));

        // Remove prop-one and update prop-two
        Files.writeString(confFile, "prop-two=updated\n");
        config.initialize(confFile);
        assertNull(config.getValue("prop-one"));
        assertEquals("updated", config.getValue("prop-two"));

        // Failed reload should preserve existing configuration
        config.initialize(tempDir.resolve("does-not-exist.properties"));
        assertEquals("updated", config.getValue("prop-two"));
    }

    @Test
    void parseArgsAndFallbackConfPath(@TempDir Path tempDir) throws IOException {
        Map<String, String> parsed = ConfigOps.parseArgs(new String[] { "--foo=bar", "--conf=/tmp/app.properties" });
        assertEquals("/tmp/app.properties", parsed.get("conf"));
        assertEquals(1, parsed.size());

        Path validConf = tempDir.resolve("custom.properties");
        Files.writeString(validConf, "prop-one=42\n");
        if (System.getenv(AppConfig.CONF_ENV_VAR) == null) {
            assertEquals(validConf, ConfigOps.getConfPath(new String[] { "--conf=" + validConf }));
            assertEquals(
                    Path.of(AppConfig.DEFAULT_CONF_LOCATION),
                    ConfigOps.getConfPath(new String[] { "--conf=" + tempDir.resolve("missing.properties") }));
        }
    }

    @Test
    void watcherHandlesBareRelativePathWithoutNpe() throws InterruptedException {
        AtomicReference<Throwable> uncaught = new AtomicReference<>();
        ConfigChangeListener listener = new ConfigChangeListener(Path.of("config.properties"));
        Thread thread = new Thread(listener, "bare-path-watcher-test");
        thread.setUncaughtExceptionHandler((t, e) -> uncaught.set(e));
        thread.start();

        Thread.sleep(150);
        assertNull(uncaught.get(), () -> "Unexpected watcher exception: " + uncaught.get());
        assertTrue(thread.isAlive(), "Watcher should stay running on bare relative path");

        thread.interrupt();
        thread.join(2000);
        assertFalse(thread.isAlive());
    }

    @Test
    void watcherReloadsFileOnModification(@TempDir Path tempDir) throws IOException, InterruptedException {
        Path confFile = tempDir.resolve("watched.properties");
        Files.writeString(confFile, "prop-one=10\nprop-two=before\n");

        ConfigChangeListener listener = new ConfigChangeListener(confFile);
        Thread thread = new Thread(listener, "reload-watcher-test");
        thread.start();

        try {
            waitUntil(() -> "before".equals(AppConfig.getInstance().getValue("prop-two")), Duration.ofSeconds(3));

            // Allow WatchService registration to complete after initial confChanged()
            Thread.sleep(150);
            Files.writeString(confFile, "prop-two=after\n");

            waitUntil(
                    () -> "after".equals(AppConfig.getInstance().getValue("prop-two"))
                            && AppConfig.getInstance().getValue("prop-one") == null,
                    Duration.ofSeconds(5));

            assertEquals("after", AppConfig.getInstance().getValue("prop-two"));
            assertNull(AppConfig.getInstance().getValue("prop-one"));
        } finally {
            thread.interrupt();
            thread.join(2000);
        }
        assertFalse(thread.isAlive());
    }

    @Test
    void appMainStartsWatcherAndLoadsConfig(@TempDir Path tempDir) throws IOException, InterruptedException {
        Path confFile = tempDir.resolve("main.properties");
        Files.writeString(confFile, "prop-one=from-main\nprop-two=hello\n");

        try {
            App.main(new String[] { "--conf=" + confFile });
            waitUntil(() -> "from-main".equals(AppConfig.getInstance().getValue("prop-one")), Duration.ofSeconds(3));
            assertEquals("hello", AppConfig.getInstance().getValue("prop-two"));
        } finally {
            for (Thread t : Thread.getAllStackTraces().keySet()) {
                if (App.WATCHER_THREAD_NAME.equals(t.getName())) {
                    t.interrupt();
                    t.join(2000);
                }
            }
        }
    }

    @Test
    void watcherIgnoresUnrelatedFilesAndHandlesInvalidOrMissingDirs(@TempDir Path tempDir)
            throws IOException, InterruptedException {
        // Invalid path with no file name (filesystem root) returns cleanly
        new ConfigChangeListener(Path.of("/")).run();

        // Missing parent directory catches IOException and returns cleanly
        new ConfigChangeListener(tempDir.resolve("no-such-dir/config.properties")).run();

        // Unrelated file change in the same directory does not overwrite current config
        Path confFile = tempDir.resolve("target.properties");
        Path otherFile = tempDir.resolve("other.properties");
        Files.writeString(confFile, "prop-one=keep-me\n");

        ConfigChangeListener listener = new ConfigChangeListener(confFile);
        Thread thread = new Thread(listener, "ignore-unrelated-test");
        thread.start();

        try {
            waitUntil(() -> "keep-me".equals(AppConfig.getInstance().getValue("prop-one")), Duration.ofSeconds(3));
            Thread.sleep(150);

            // Set in-memory config to another value, then modify otherFile; watcher must ignore it
            Files.writeString(otherFile, "prop-one=from-other\n");
            AppConfig.getInstance().initialize(otherFile);
            Thread.sleep(150);
            assertEquals("from-other", AppConfig.getInstance().getValue("prop-one"));
        } finally {
            thread.interrupt();
            thread.join(2000);
        }
        assertFalse(thread.isAlive());
    }

    private static void waitUntil(BooleanSupplier condition, Duration timeout)
            throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() >= deadline) {
                break;
            }
            Thread.sleep(25);
        }
        assertTrue(condition.getAsBoolean(), "Condition not met within " + timeout);
    }
}