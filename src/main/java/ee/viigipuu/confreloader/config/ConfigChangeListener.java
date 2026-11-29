package ee.viigipuu.confreloader.config;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ConfigChangeListener implements Runnable {

	private final Path filePath;
	private String configFileName;

	private static final Logger LOG = LoggerFactory.getLogger(ConfigChangeListener.class);

	public ConfigChangeListener(Path filePath) {
		this.filePath = filePath.toAbsolutePath().normalize();
	}

	@Override
	public void run() {
		register(this.filePath);
	}

	private void register(Path targetPath) {
		Path fileName = targetPath.getFileName();
		if (fileName == null || targetPath.getParent() == null) {
			LOG.error("Invalid configuration file path: {}", targetPath);
			return;
		}
		this.configFileName = fileName.toString();

		confChanged(targetPath);
		try {
			startWatcher(targetPath);
		} catch (IOException ioe) {
			LOG.error("Watcher failed for {}", targetPath, ioe);
		}
	}

	private void startWatcher(Path targetPath) throws IOException {
		Path parentDir = targetPath.getParent();
		try (WatchService watchService = FileSystems.getDefault().newWatchService()) {
			parentDir.register(watchService, StandardWatchEventKinds.ENTRY_MODIFY);

			while (!Thread.currentThread().isInterrupted()) {
				try {
					WatchKey watchKey = watchService.take();

					// Prevent receiving two separate ENTRY_MODIFY events: file modified
					// and timestamp updated. Instead, receive one ENTRY_MODIFY event
					// with two counts.
					Thread.sleep(50);

					for (WatchEvent<?> watchEvent : watchKey.pollEvents()) {
						if (watchEvent.context() instanceof Path changedPath
								&& changedPath.getFileName().toString().equals(configFileName)) {
							confChanged(targetPath);
						}
					}

					if (!watchKey.reset()) {
						LOG.warn("Could not reset the watch key!");
						break;
					}
				} catch (InterruptedException ie) {
					Thread.currentThread().interrupt();
					break;
				}
			}
		}
	}

	public void confChanged(Path filePath) {

		LOG.info("Refreshing the configuration.");
		AppConfig.getInstance().initialize(filePath);
		LOG.debug("prop-one: {}", AppConfig.getInstance().getValue("prop-one"));
		LOG.debug("prop-two: {}", AppConfig.getInstance().getValue("prop-two"));
	}
}
