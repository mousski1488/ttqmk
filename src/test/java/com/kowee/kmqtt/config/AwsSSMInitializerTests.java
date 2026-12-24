package com.kowee.kmqtt.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.model.GetParametersRequest;
import software.amazon.awssdk.services.ssm.model.GetParametersResponse;
import software.amazon.awssdk.services.ssm.model.Parameter;

class AwsSSMInitializerTests {

	private final SsmClient client = mock(SsmClient.class);

	private void respond(Parameter... parameters) {
		when(client.getParameters(any(GetParametersRequest.class)))
				.thenReturn(GetParametersResponse.builder().parameters(parameters).build());
	}

	private Parameter parameter(String name, String value) {
		return Parameter.builder().name(name).value(value).build();
	}

	@Test
	void requestsDecryptionAndMapsParametersByName() {
		String prefix = "/platform/prod/mqtt/";
		respond(parameter(prefix + "app-password", "sample"),
				parameter(prefix + "ssl-failover-url", "ssl://broker:8883"),
				parameter(prefix + "app-user", "publisher"));

		var properties = AwsSSMInitializer.loadMqttProperties(client, "platform", "prod");

		verify(client).getParameters(GetParametersRequest.builder()
				.names(prefix + "ssl-failover-url", prefix + "app-user", prefix + "app-password")
				.withDecryption(true).build());
		assertThat(properties).containsEntry("mqtt.ssl-failover-url", "ssl://broker:8883")
				.containsEntry("mqtt.app-user", "publisher")
				.containsEntry("mqtt.app-password", "sample");
	}

	@Test
	void acceptsAnonymousLocalBroker() {
		respond(parameter("/local/dev/mqtt/ssl-failover-url", "tcp://localhost:1883"));
		assertThat(AwsSSMInitializer.loadMqttProperties(client, "local", "dev"))
				.containsEntry("mqtt.app-user", "").containsEntry("mqtt.app-password", "");
	}

	@Test
	void rejectsPartialLocalCredentials() {
		respond(parameter("/local/dev/mqtt/ssl-failover-url", "tcp://localhost:1883"),
				parameter("/local/dev/mqtt/app-user", "publisher"));
		assertThatThrownBy(() -> AwsSSMInitializer.loadMqttProperties(client, "local", "dev"))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("/mqtt/app-password");
	}

	@Test
	void rejectsAnonymousProductionBroker() {
		respond(parameter("/platform/prod/mqtt/ssl-failover-url", "ssl://broker:8883"));
		assertThatThrownBy(() -> AwsSSMInitializer.loadMqttProperties(client, "platform", "prod"))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("/mqtt/app-user");
	}
}
