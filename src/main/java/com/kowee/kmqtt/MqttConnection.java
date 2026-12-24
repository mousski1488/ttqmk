package com.kowee.kmqtt;

import java.util.UUID;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "mqtt.enabled", havingValue = "true", matchIfMissing = true)
class MqttConnection {

	private static final Logger log = LoggerFactory.getLogger(MqttConnection.class);
	private final MqttClient client;
	private final MqttConnectOptions options = new MqttConnectOptions();

	MqttConnection(@Value("${mqtt.broker-url}") String brokerUrl,
			@Value("${mqtt.user}") String username,
			@Value("${mqtt.password}") String password) throws MqttException {
		client = new MqttClient(brokerUrl, "kmqtt-" + UUID.randomUUID(), new MemoryPersistence());
		if (!username.isEmpty()) {
			options.setUserName(username);
			options.setPassword(password.toCharArray());
		}
	}

	@PostConstruct
	void connect() throws MqttException {
		options.setCleanSession(true);
		options.setAutomaticReconnect(true);
		options.setConnectionTimeout(5);
		client.connect(options);
		log.info("MQTT connected as {}", client.getClientId());
	}

	@PreDestroy
	void close() throws MqttException {
		try {
			if (client.isConnected()) {
				client.disconnect();
			}
		} finally {
			client.close();
		}
	}
}
