package com.speclint.config;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serves the compiled React application and returns index.html for client-side routes, so that
 * reloading a page such as /reviews works. Missing files and unknown API paths still return 404.
 */
@Configuration(proxyBeanMethods = false)
class SpaWebConfig implements WebMvcConfigurer {

	private static final String STATIC_LOCATION = "classpath:/static/";

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		registry.addResourceHandler("/**")
			.addResourceLocations(STATIC_LOCATION)
			.resourceChain(true)
			.addResolver(new SpaResourceResolver());
	}

	private static final class SpaResourceResolver extends PathResourceResolver {

		private static final Resource INDEX = new ClassPathResource("static/index.html");

		@Override
		protected Resource getResource(String resourcePath, Resource location) throws IOException {
			Resource resource = super.getResource(resourcePath, location);
			if (resource != null) {
				return resource;
			}
			return isClientRoute(resourcePath) && INDEX.exists() ? INDEX : null;
		}

		private static boolean isClientRoute(String path) {
			return !path.equals("api") && !path.startsWith("api/") && !path.contains(".");
		}

	}

}
