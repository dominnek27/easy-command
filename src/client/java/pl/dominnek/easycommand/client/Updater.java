package pl.dominnek.easycommand.client;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import pl.dominnek.easycommand.EasyCommand;

/**
 * Aktualizacje z GitHub Releases. Sprawdza wersję po otwarciu menu, a pobiera dopiero po kliknięciu.
 * Nowy plik ląduje obok starego (Windows blokuje stary, gdy gra działa). Fabric wybiera nowszy,
 * a stary znika przy następnym starcie.
 */
public final class Updater {
	private static final String REPO = "dominnek27/easy-command";
	private static final long MAX_SIZE = 20_000_000;

	public enum State { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, INSTALLED, ERROR }

	record Release(String version, String url, String sha256) { }

	private static volatile State state = State.IDLE;
	private static volatile String error = "";
	private static volatile Release latest;
	private static String current = "0";
	private static Path jar;

	private Updater() { }

	public static void init() {
		ModContainer mod = FabricLoader.getInstance().getModContainer(EasyCommand.MOD_ID).orElse(null);
		if (mod == null) return;
		current = mod.getMetadata().getVersion().getFriendlyString();

		try {
			List<Path> paths = mod.getOrigin().getPaths();
			if (paths.size() == 1 && Files.isRegularFile(paths.get(0))) jar = paths.get(0);
		} catch (RuntimeException e) {
			jar = null; // mod uruchomiony inaczej niż z folderu mods
		}

		if (jar != null) removeOld(jar, current);
	}

	public static State state() {
		return state;
	}

	public static String label() {
		return switch (state) {
			case IDLE -> "Wersja " + current + " - sprawdź aktualizacje";
			case CHECKING -> "Sprawdzam...";
			case UP_TO_DATE -> "Wersja " + current + " jest najnowsza";
			case AVAILABLE -> "Aktualizuj: " + current + " -> " + latest.version();
			case DOWNLOADING -> "Pobieram " + latest.version() + "...";
			case INSTALLED -> "Pobrano " + latest.version() + ", zrestartuj grę";
			case ERROR -> error + " (kliknij, by ponowić)";
		};
	}

	public static void click() {
		switch (state) {
			case AVAILABLE -> run(State.DOWNLOADING, Updater::download);
			case IDLE, UP_TO_DATE, ERROR -> run(State.CHECKING, Updater::check);
			default -> { }
		}
	}

	/** Raz na uruchomienie gry, przy pierwszym otwarciu menu. */
	public static void checkOnce() {
		if (state == State.IDLE) click();
	}

	private interface Task {
		State run() throws Exception;
	}

	private static void run(State busy, Task task) {
		state = busy;
		Thread thread = new Thread(() -> {
			try {
				state = task.run();
			} catch (UpdateException e) {
				error = e.getMessage();
				state = State.ERROR;
			} catch (Exception e) {
				error = "Brak połączenia";
				state = State.ERROR;
			}
		}, "Easy Command Updater");
		thread.setDaemon(true);
		thread.start();
	}

	static class UpdateException extends Exception {
		UpdateException(String message) {
			super(message);
		}
	}

	private static State check() throws Exception {
		HttpResponse<InputStream> response = get("https://api.github.com/repos/" + REPO + "/releases/latest");

		try (InputStream body = response.body()) {
			if (response.statusCode() == 404) throw new UpdateException("Brak wydań na GitHubie");
			if (response.statusCode() != 200) throw new UpdateException("GitHub: błąd " + response.statusCode());
			latest = parse(new String(limited(body), StandardCharsets.UTF_8));
		}

		return compare(latest.version(), current) > 0 ? State.AVAILABLE : State.UP_TO_DATE;
	}

	private static State download() throws Exception {
		if (jar == null) throw new UpdateException("Mod nie jest w folderze mods");
		HttpResponse<InputStream> response = get(latest.url());
		byte[] data;

		try (InputStream body = response.body()) {
			if (response.statusCode() != 200) throw new UpdateException("GitHub: błąd " + response.statusCode());
			data = limited(body);
		}

		install(data, latest, jar);
		return State.INSTALLED;
	}

	private static HttpResponse<InputStream> get(String url) throws Exception {
		HttpClient client = HttpClient.newBuilder()
				.followRedirects(HttpClient.Redirect.NORMAL)
				.connectTimeout(Duration.ofSeconds(15)).build();
		return client.send(HttpRequest.newBuilder(URI.create(url))
				.timeout(Duration.ofSeconds(60))
				.header("User-Agent", "easy-command/" + current).build(), HttpResponse.BodyHandlers.ofInputStream());
	}

	private static byte[] limited(InputStream in) throws IOException, UpdateException {
		byte[] data = in.readNBytes((int) MAX_SIZE + 1);
		if (data.length > MAX_SIZE) throw new UpdateException("Plik jest za duży");
		return data;
	}

	static Release parse(String json) throws UpdateException {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		String version = root.get("tag_name").getAsString().replaceFirst("^v", "");
		if (!version.matches("\\d+(\\.\\d+)*")) throw new UpdateException("Dziwny numer wersji");

		for (JsonElement element : root.getAsJsonArray("assets")) {
			JsonObject asset = element.getAsJsonObject();
			String name = asset.get("name").getAsString();
			String url = asset.get("browser_download_url").getAsString();
			if (!name.endsWith(".jar") || name.endsWith("-sources.jar")) continue;
			if (!url.startsWith("https://github.com/" + REPO + "/releases/download/")) continue;
			JsonElement digest = asset.get("digest");
			String sha = digest != null && !digest.isJsonNull() && digest.getAsString().startsWith("sha256:")
					? digest.getAsString().substring(7) : "";
			return new Release(version, url, sha);
		}

		throw new UpdateException("Wydanie nie ma pliku .jar");
	}

	/** Zapisuje plik dopiero po sprawdzeniu, że to na pewno ten mod w tej wersji. */
	static Path install(byte[] data, Release release, Path currentJar) throws Exception {
		if (!release.sha256().isEmpty()) {
			String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
			if (!sha.equalsIgnoreCase(release.sha256())) throw new UpdateException("Uszkodzony plik");
		}

		Path folder = currentJar.toAbsolutePath().getParent();
		Path temp = folder.resolve("easy-command.pobieranie");

		try {
			Files.write(temp, data);
			if (!release.version().equals(modVersion(temp))) throw new UpdateException("To nie jest ten mod");
			Path target = folder.resolve("easy-command-" + release.version() + ".jar");
			if (target.equals(currentJar.toAbsolutePath())) target = folder.resolve("easy-command-" + release.version() + "-nowy.jar");
			return Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
		} finally {
			Files.deleteIfExists(temp);
		}
	}

	/** Usuwa z folderu mods tylko starsze wersje Easy Command. */
	static void removeOld(Path currentJar, String version) {
		Path self = currentJar.toAbsolutePath();

		try (DirectoryStream<Path> files = Files.newDirectoryStream(self.getParent(), "*.jar")) {
			for (Path file : files) {
				if (file.toAbsolutePath().equals(self)) continue;
				String other = modVersion(file);
				if (other == null || compare(other, version) >= 0) continue;

				try {
					Files.delete(file);
				} catch (IOException ignored) {
					// Zablokowany plik nie przeszkadza, spróbujemy przy następnym starcie.
				}
			}
		} catch (IOException ignored) {
			// Sprzątanie nie jest konieczne do działania moda.
		}
	}

	/** Wersja z fabric.mod.json albo null, jeśli to nie Easy Command. */
	private static String modVersion(Path file) {
		try (ZipFile zip = new ZipFile(file.toFile())) {
			ZipEntry entry = zip.getEntry("fabric.mod.json");
			if (entry == null) return null;

			try (InputStream in = zip.getInputStream(entry)) {
				JsonObject json = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
				return EasyCommand.MOD_ID.equals(json.get("id").getAsString()) ? json.get("version").getAsString() : null;
			}
		} catch (Exception e) {
			return null;
		}
	}

	static int compare(String a, String b) {
		String[] x = a.split("[^0-9]+"), y = b.split("[^0-9]+");

		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			int diff = Long.compare(number(x, i), number(y, i));
			if (diff != 0) return diff;
		}

		return 0;
	}

	private static long number(String[] parts, int index) {
		return index < parts.length && !parts[index].isEmpty() ? Long.parseLong(parts[index]) : 0;
	}
}
