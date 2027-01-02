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

import org.eclipse.jetty.client.HttpClient;

import xyz.opcal.tools.client.ClientConfig;
import xyz.opcal.tools.client.RandomUserClient;
import xyz.opcal.tools.client.RandomUserClientFactory;

/**
 * {@link RandomUserClientFactory} producing the Jetty-backed {@link RandomUserClient}.
 *
 * <p>It is registered via SPI
 * ({@code META-INF/services/xyz.opcal.tools.client.RandomUserClientFactory}), so
 * {@link RandomUserClient.Builder#build()} auto-discovers it. It carries no configuration of
 * its own: the API base URL and timeout arrive through {@link #create(ClientConfig)}, and the
 * factory is instantiated by {@link java.util.ServiceLoader} using its no-arg constructor.
 *
 * <p>The underlying Jetty {@link HttpClient} is started before the client is returned, and its
 * connect and idle timeouts derive from the configured timeout; connection management otherwise
 * uses Jetty's internal defaults and is reused across every request of the created client.
 */
public class JettyRandomUserClientFactory implements RandomUserClientFactory {

	/**
	 * Creates a new client from the supplied configuration, starting a Jetty {@link HttpClient}
	 * whose connect and idle timeouts are derived from the configured timeout.
	 *
	 * @param config the resolved client configuration (API base URL and HTTP timeout).
	 * @return a new Jetty-backed client.
	 */
	@Override
	public RandomUserClient create(ClientConfig config) {
		HttpClient httpClient = new HttpClient();
		if (config.timeout() != null) {
			httpClient.setConnectTimeout(config.timeout().toMillis());
			httpClient.setIdleTimeout(config.timeout().toMillis());
		}
		try {
			httpClient.start();
		} catch (Exception e) {
			throw new IllegalStateException("Failed to start Jetty HttpClient", e);
		}
		return new JettyRandomUserClient(httpClient, config);
	}
}
