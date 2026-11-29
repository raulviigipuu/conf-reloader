package ee.viigipuu.confreloader.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Configuration loader/holder
 */
public class AppConfig {

	public static final String CONF_ENV_VAR = "APP_CONF";
	public static final String DEFAULT_CONF_LOCATION = "src/main/resources/config.properties";

	private static final AppConfig INSTANCE = new AppConfig();
	private static final Logger LOG = LoggerFactory.getLogger(AppConfig.class);

	private volatile Properties configuration = new Properties();

	// Singleton
	private AppConfig() {
	}

	public static AppConfig getInstance() {
		return INSTANCE;
	}

	/**
	 * App conf setup
	 * 
	 * @param filePath - configuration file path
	 */
	public synchronized void initialize(final Path filePath) {
		Properties updated = new Properties();
		try (InputStream inStream = Files.newInputStream(filePath)) {
			updated.load(inStream);
			this.configuration = updated;
		} catch (IOException ioe) {
			LOG.error("Failed to load configuration from {}", filePath, ioe);
		}
	}

	public String getValue(final String key) {
		return configuration.getProperty(key);
	}
}
