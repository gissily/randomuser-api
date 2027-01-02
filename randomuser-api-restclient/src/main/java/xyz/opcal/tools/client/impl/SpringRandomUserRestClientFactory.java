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

import java.net.http.HttpClient;
import java.time.Duration;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.client.RestClient;

import xyz.opcal.tools.client.ClientConfig;
import xyz.opcal.tools.client.RandomUserClient;
import xyz.opcal.tools.client.RandomUserClientFactory;

/**
 * {@link RandomUserClientFactory} producing a synchronous RestClient-backed client.
 *
 * <p>The factory uses an explicit JDK transport and receives the API base URL
 * and timeout through {@link #create(ClientConfig)}. It is registered through
 * the service-loader contract and does not require a Spring application context.
 */
public class SpringRandomUserRestClientFactory implements RandomUserClientFactory {

	@Override
	public RandomUserClient create(ClientConfig config) {
		Duration timeout = config.timeout();
		HttpClient.Builder httpClientBuilder = HttpClient.newBuilder();
		if (timeout != null) {
			httpClientBuilder.connectTimeout(timeout);
		}
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClientBuilder.build());
		if (timeout != null) {
			requestFactory.setReadTimeout(timeout);
		}
		RestClient restClient = RestClient.builder()
				.baseUrl(config.apiUrl())
				.requestFactory(requestFactory)
				.configureMessageConverters(converters -> converters.withJsonConverter(new JacksonJsonHttpMessageConverter(
						JsonMapper.builder().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false).build())))
				.build();
		return new SpringRandomUserRestClient(restClient);
	}

}
