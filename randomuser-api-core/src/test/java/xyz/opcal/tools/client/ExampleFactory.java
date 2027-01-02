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

package xyz.opcal.tools.client;

import xyz.opcal.tools.client.impl.JDKRandomUserClientFactory;

/**
 * Lightweight test-only {@link RandomUserClientFactory} used to exercise explicit implementation
 * selection and SPI discovery. It wraps the JDK {@code HttpClient} factory and is never shipped as
 * production code. It is {@code public} with a public no-arg constructor so that
 * {@link java.util.ServiceLoader} can instantiate it.
 */
public class ExampleFactory implements RandomUserClientFactory {

	@Override
	public RandomUserClient create(ClientConfig config) {
		return new JDKRandomUserClientFactory().create(config);
	}
}
