package com.ats.platform;

import java.net.URI;
import java.net.URISyntaxException;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PlatformApplication {

	public static void main(String[] args) {
		normalizeDatabaseUrl();
		SpringApplication.run(PlatformApplication.class, args);
	}

	/**
	 * Render (and several other PaaS providers) inject a Postgres connection as
	 * {@code postgres://user:pass@host:port/db}, not the {@code jdbc:postgresql://}
	 * form Spring Data JPA needs. If DB_URL arrives in that shape, rewrite it to a
	 * JDBC URL here — credentials are supplied separately via DB_USERNAME/
	 * DB_PASSWORD, so they're stripped rather than embedded in the URL.
	 */
	private static void normalizeDatabaseUrl() {
		String dbUrl = System.getenv("DB_URL");
		String jdbcUrl = toJdbcUrl(dbUrl);
		if (jdbcUrl != null) {
			System.setProperty("DB_URL", jdbcUrl);
		}
	}

	/**
	 * Returns a {@code jdbc:postgresql://} URL if {@code rawUrl} is a bare
	 * {@code postgres://}/{@code postgresql://} connection string, or {@code null}
	 * if no rewrite is needed (already JDBC, absent, or unparseable).
	 */
	static String toJdbcUrl(String rawUrl) {
		if (rawUrl == null || rawUrl.startsWith("jdbc:")) {
			return null;
		}
		try {
			URI uri = new URI(rawUrl.replaceFirst("^postgres://", "postgresql://"));
			int port = uri.getPort() == -1 ? 5432 : uri.getPort();
			return "jdbc:postgresql://" + uri.getHost() + ":" + port + uri.getPath();
		} catch (URISyntaxException e) {
			// Leave DB_URL untouched; startup will fail with a clear JDBC connection
			// error instead of an opaque one from this normalization step.
			return null;
		}
	}

}
