/*
 * Copyright 2020-2026 Opcal.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package xyz.opcal.tools.client.impl;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.opcal.tools.client.RandomUserClient;

/**
 * Tests for selection through the existing builder and service loader.
 */
class SpringRandomUserRestClientSelectionTest {

	@AfterEach
	void clearSystemProperty() {
		System.clearProperty(RandomUserClient.SYSTEM_PROPERTY_IMPLEMENTATION);
	}

	@Test
	@DisplayName("explicit selection works without a Spring context")
	void explicitSelection() {
		assertInstanceOf(SpringRandomUserRestClient.class,
				RandomUserClient.builder().implementation(SpringRandomUserRestClientFactory.class).build());
	}

	@Test
	@DisplayName("system property selects the RestClient factory")
	void systemPropertySelection() {
		System.setProperty(RandomUserClient.SYSTEM_PROPERTY_IMPLEMENTATION, SpringRandomUserRestClientFactory.class.getName());
		assertInstanceOf(SpringRandomUserRestClient.class, RandomUserClient.builder().build());
	}

	@Test
	@DisplayName("service loader discovers the provider on the module classpath")
	void serviceLoaderSelection() {
		assertInstanceOf(SpringRandomUserRestClient.class, RandomUserClient.builder().build());
	}

	@Test
	@DisplayName("explicit selection takes precedence over the system property")
	void explicitSelectionPrecedence() {
		System.setProperty(RandomUserClient.SYSTEM_PROPERTY_IMPLEMENTATION, "missing.Factory");
		assertInstanceOf(SpringRandomUserRestClient.class,
				RandomUserClient.builder().implementation(SpringRandomUserRestClientFactory.class).build());
	}

	@Test
	@DisplayName("builder API URL and timeout build a RestClient implementation")
	void builderConfiguration() {
		assertInstanceOf(SpringRandomUserRestClient.class, RandomUserClient.builder()
				.apiUrl(RandomUserClient.DEFAULT_API_URL)
				.timeout(Duration.ofSeconds(7))
				.implementation(SpringRandomUserRestClientFactory.class)
				.build());
	}

}
