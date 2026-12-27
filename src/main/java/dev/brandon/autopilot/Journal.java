package dev.brandon.autopilot;

import com.google.gson.Gson;
import java.nio.file.*;
import java.util.*;

/** One JSON line per thing that happened, so runs can be compared and the useful tricks counted. */
final class Journal {
	private static final Gson GSON = new Gson();
	private final Path file;
	Journal(Path file) throws java.io.IOException { this.file = file; Files.createDirectories(file.getParent()); }
	synchronized void log(String event, Object... kv) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("at", java.time.LocalDateTime.now().withNano(0).toString());
		m.put("event", event);
		for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
		String line = GSON.toJson(m);
		org.slf4j.LoggerFactory.getLogger("autopilot").info(line);
		try { Files.writeString(file, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (java.io.IOException ignored) {}
	}
}
