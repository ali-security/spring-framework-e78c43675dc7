/*
 * Copyright 2002-2019 the original author or authors.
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

package org.springframework.web.servlet.resource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.test.MockHttpServletRequest;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link GzipResourceResolver}.
 */
@SuppressWarnings("deprecation")
public class GzipResourceResolverTests {

	private ResourceResolverChain resolver;

	private List<Resource> locations;


	@BeforeClass
	public static void createGzippedResources() throws IOException {
		EncodedResourceResolverTests.createGzippedFile("/js/foo.js");
	}


	@Before
	public void setup() {
		List<ResourceResolver> resolvers = new ArrayList<>();
		resolvers.add(new CachingResourceResolver(new ConcurrentMapCache("resourceCache")));
		resolvers.add(new GzipResourceResolver());
		resolvers.add(new PathResourceResolver());
		this.resolver = new DefaultResourceResolverChain(resolvers);

		this.locations = new ArrayList<>();
		this.locations.add(new ClassPathResource("test/", getClass()));
	}


	@Test
	public void resolveGzipped() {
		String file = "js/foo.js";
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/js/foo.js");
		request.addHeader("Accept-Encoding", "GZIP;q=1.0");
		Resource resolved = this.resolver.resolveResource(request, file, this.locations);

		assertEquals(getResource(file + ".gz").getDescription(), resolved.getDescription());
		assertEquals(getResource(file).getFilename(), resolved.getFilename());
		assertTrue(resolved instanceof HttpResource);
		HttpHeaders headers = ((HttpResource) resolved).getResponseHeaders();
		assertEquals("gzip", headers.getFirst(HttpHeaders.CONTENT_ENCODING));
	}

	@Test
	public void resolveWithAcceptEncodingContainingGzipAsSubstring() {
		String file = "js/foo.js";
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/js/foo.js");
		request.addHeader("Accept-Encoding", "xgzip, gzip-not");
		Resource resolved = this.resolver.resolveResource(request, file, this.locations);

		assertEquals(getResource(file).getDescription(), resolved.getDescription());
		assertFalse(resolved instanceof HttpResource);
	}

	@Test
	public void resolveFromCacheWithAcceptEncodingContainingGzipAsSubstring() {
		// 1. Resolve with a coding that only contains "gzip" as a substring
		String file = "js/foo.js";
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/js/foo.js");
		request.addHeader("Accept-Encoding", "xgzip");
		Resource resolved = this.resolver.resolveResource(request, file, this.locations);

		assertEquals(getResource(file).getDescription(), resolved.getDescription());
		assertFalse(resolved instanceof HttpResource);

		// 2. Resolve without Accept-Encoding: the cache must not hold the .gz variant
		request = new MockHttpServletRequest("GET", "/js/foo.js");
		resolved = this.resolver.resolveResource(request, file, this.locations);

		assertEquals(getResource(file).getDescription(), resolved.getDescription());
		assertEquals(getResource(file).getFilename(), resolved.getFilename());
		assertFalse(resolved instanceof HttpResource);
	}

	private Resource getResource(String filePath) {
		return new ClassPathResource("test/" + filePath, getClass());
	}

}
