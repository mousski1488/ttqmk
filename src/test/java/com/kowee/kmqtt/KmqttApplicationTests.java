package com.kowee.kmqtt;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@SpringBootTest(properties = {
		"mqtt.enabled=false",
		"mqtt.ssl-failover-url=ssl://broker:8883",
		"mqtt.app-user=publisher",
		"mqtt.app-password=sample"
})
class KmqttApplicationTests {

	@Test
	void mapsSsmPropertiesThroughYaml(@Autowired Environment environment) {
		assertThat(environment.getProperty("mqtt.broker-url")).isEqualTo("ssl://broker:8883");
		assertThat(environment.getProperty("mqtt.user")).isEqualTo("publisher");
		assertThat(environment.getProperty("mqtt.password")).isEqualTo("sample");
	}
}
