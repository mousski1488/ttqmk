package com.kowee.kmqtt.config;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParametersRequest;

public class AwsSSMInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

	private static final List<String> SUFFIXES_TO_FETCH = List.of(
			"mqtt/ssl-failover-url", "mqtt/app-user", "mqtt/app-password");

	@Override
	public void initialize(ConfigurableApplicationContext context) {
		var environment = context.getEnvironment();
		if (environment.acceptsProfiles(Profiles.of("test"))) {
			return;
		}

		String platform = environment.getRequiredProperty("app.platform");
		String env = environment.getRequiredProperty("app.env");
		if (platform.isBlank() || env.isBlank()) {
			throw new IllegalStateException("PLATFORM and ENV must be set");
		}

		try (SsmClient client = buildSsmClient(env)) {
			var properties = loadMqttProperties(client, platform, env);
			environment.getPropertySources().addFirst(new MapPropertySource("mqtt-ssm", properties));
		}
	}

	static Map<String, Object> loadMqttProperties(SsmClient client, String platform, String env) {
		String prefix = "/" + platform + "/" + env + "/";
		var request = GetParametersRequest.builder()
				.names(SUFFIXES_TO_FETCH.stream().map(suffix -> prefix + suffix).toList())
				.withDecryption(true)
				.build();

		Map<String, Object> properties = new HashMap<>();
		for (var parameter : client.getParameters(request).parameters()) {
			String suffix = parameter.name().substring(prefix.length());
			if (parameter.value().isBlank()) {
				throw new IllegalStateException("Empty SSM parameter: " + parameter.name());
			}
			properties.put(suffix.replace('/', '.'), parameter.value());
		}

		if ("local".equals(platform) && "dev".equals(env)
				&& !properties.containsKey("mqtt.app-user") && !properties.containsKey("mqtt.app-password")) {
			properties.put("mqtt.app-user", "");
			properties.put("mqtt.app-password", "");
		}
		for (String suffix : SUFFIXES_TO_FETCH) {
			if (!properties.containsKey(suffix.replace('/', '.'))) {
				throw new IllegalStateException("Missing SSM parameter: " + prefix + suffix);
			}
		}
		return properties;
	}

	private SsmClient buildSsmClient(String env) {
		var builder = SsmClient.builder();
		if ("dev".equals(env)) {
			builder.endpointOverride(URI.create("http://localhost:4566"))
					.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
					.region(Region.US_EAST_1);
		}
		return builder.build();
	}
}
