package ee.viigipuu.confreloader.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigOpsTest {

    @Test
    void parseArgsExtractsConfOption() {
        Map<String, String> parsed = ConfigOps.parseArgs(new String[] { "--foo=bar", "--conf=/tmp/app.properties" });
        assertEquals("/tmp/app.properties", parsed.get("conf"));
        assertEquals(1, parsed.size());
    }

    @Test
    void getConfPathUsesEnvironmentFirstThenCliThenDefault(@TempDir Path tempDir) throws IOException {
        Path envConf = tempDir.resolve("env.properties");
        Path cliConf = tempDir.resolve("cli.properties");
        Files.writeString(envConf, "prop-one=env\n");
        Files.writeString(cliConf, "prop-one=cli\n");

        // Environment variable takes precedence over CLI argument
        assertEquals(
                envConf,
                ConfigOps.getConfPath(new String[] { "--conf=" + cliConf }, key -> envConf.toString()));

        // Blank or non-existent environment variable falls back to CLI argument
        assertEquals(
                cliConf,
                ConfigOps.getConfPath(new String[] { "--conf=" + cliConf }, key -> ""));
        assertEquals(
                cliConf,
                ConfigOps.getConfPath(
                        new String[] { "--conf=" + cliConf },
                        key -> tempDir.resolve("missing-env.properties").toString()));

        // Missing CLI file falls back to default location
        assertEquals(
                Path.of(AppConfig.DEFAULT_CONF_LOCATION),
                ConfigOps.getConfPath(
                        new String[] { "--conf=" + tempDir.resolve("missing-cli.properties") },
                        key -> null));
    }
}
