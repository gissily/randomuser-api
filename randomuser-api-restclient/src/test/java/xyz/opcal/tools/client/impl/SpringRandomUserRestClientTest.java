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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import xyz.opcal.tools.client.RandomUserClient;
import xyz.opcal.tools.request.ApiVersion;
import xyz.opcal.tools.request.RandomuserRequest;
import xyz.opcal.tools.response.RandomuserResponse;
import xyz.opcal.tools.response.result.User;

/**
 * Integration tests exercising the real randomuser.me API through the RestClient client.
 */
class SpringRandomUserRestClientTest {

	private static RandomUserClient liveClient() {
		String apiUrl = System.getenv().getOrDefault("CUSTOMER_RUSER_API_URL", RandomUserClient.DEFAULT_API_URL);
		return RandomUserClient.builder()
				.apiUrl(apiUrl)
				.timeout(Duration.ofSeconds(30))
				.implementation(SpringRandomUserRestClientFactory.class)
				.build();
	}

	@Test
	@DisplayName("random(Request) returns a typed RandomuserResponse from the live API")
	void randomLatest() {
		RandomuserResponse response = liveClient().random(RandomuserRequest.builder().seed("restclient1").build());

		assertNotNull(response);
		assertNotNull(response.getResults());
		assertFalse(response.getResults().isEmpty());
		assertEquals("restclient1", response.getInfo().getSeed());
	}

	@Test
	@DisplayName("versioned random(Request) returns a raw Map from the live API")
	void versionedRequest() {
		Map<String, Object> response = liveClient().random(ApiVersion.V1_1, RandomuserRequest.builder().seed("restclient2").build());

		assertNotNull(response);
		assertNotNull(response.get("results"));
		assertFalse(((List<?>) response.get("results")).isEmpty());
		assertEquals("restclient2", ((Map<?, ?>) response.get("info")).get("seed"));
	}

	@Test
	@DisplayName("versioned random(Map) returns a raw Map from the live API")
	void versionedQueryMap() {
		Map<String, Object> response = liveClient().random(ApiVersion.V1_1, Map.of("seed", "restclient3"));

		assertNotNull(response);
		assertNotNull(response.get("results"));
	}

	@Test
	@DisplayName("live response deserializes into the core User POJO")
	void deserializesUser() {
		RandomuserResponse response = liveClient().random(RandomuserRequest.builder().seed("restclient4").build());

		assertNotNull(response.getResults());
		User user = response.getResults().get(0);
		assertNotNull(user);
		assertNotNull(user.getName());
		assertNotNull(user.getLocation());
		assertNotNull(user.getLogin());
	}

	@Test
	@DisplayName("configured apiUrl and timeout are honoured by the RestClient client")
	void configuredUrlAndTimeout() {
		String apiUrl = System.getenv().getOrDefault("CUSTOMER_RUSER_API_URL", RandomUserClient.DEFAULT_API_URL);
		RandomUserClient client = RandomUserClient.builder()
				.apiUrl(apiUrl)
				.timeout(Duration.ofSeconds(10))
				.implementation(SpringRandomUserRestClientFactory.class)
				.build();
		RandomuserResponse response = client.random(RandomuserRequest.builder().seed("restclient5").build());

		assertNotNull(response);
		assertNotNull(response.getResults());
		assertFalse(response.getResults().isEmpty());
		assertEquals("restclient5", response.getInfo().getSeed());
	}

}
