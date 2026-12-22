package com.kpssprep.common;

import java.io.IOException;
import java.time.Duration;

import org.springframework.boot.web.server.MimeMappings;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.servlet.server.ConfigurableServletWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Arayüzü (React) backend'in kendisinin sunmasını sağlar: tek program, tek adres (http://localhost:8080).
 *
 * <p>Sorun: React Router adresleri tarayıcıda yönetir. /coach sayfasındayken F5'e basınca tarayıcı sunucudan
 * "/coach" diye bir dosya ister; böyle bir dosya yoktur ve 404 döner. Çözüm: dosya olarak bulunamayan ve
 * /api ile başlamayan her istekte index.html döndürmek. React yüklenince adrese bakıp doğru sayfayı çizer.
 *
 * <p>/api istekleri buraya hiç uğramaz (önce controller'lar eşleşir); yine de bilinmeyen bir /api adresi
 * sessizce index.html'e dönüşmesin diye açıkça dışarıda bırakılır, böylece 404 olarak kalır.
 *
 * <p>Arayüz derlenmemişse (static/index.html yoksa) hiçbir şey değişmez: geliştirmede Vite (5173) kullanılır.
 */
@Configuration
public class SpaFallbackConfig implements WebMvcConfigurer {

    static final String STATIC_DIR = "static/";

    /** PWA manifest'i doğru türle gönderilsin (varsayılan application/octet-stream). */
    @Bean
    WebServerFactoryCustomizer<ConfigurableServletWebServerFactory> manifestMimeType() {
        return factory -> {
            MimeMappings mappings = new MimeMappings(MimeMappings.DEFAULT);
            mappings.add("webmanifest", "application/manifest+json");
            factory.setMimeMappings(mappings);
        };
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Vite bu dosyaların adına içeriğin özetini yazar (index-D7Vcc1.js): içerik değişirse ad da değişir.
        // Bu yüzden tarayıcı bir kez indirip saklayabilir. index.html saklanmaz, hep güncel adları gösterir.
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("classpath:/" + STATIC_DIR + "assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/" + STATIC_DIR)
                .resourceChain(true)
                .addResolver(new SpaResolver());
    }

    static class SpaResolver extends PathResourceResolver {
        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource requested = location.createRelative(resourcePath);
            if (requested.exists() && requested.isReadable()) {
                return requested;
            }
            return isClientRoute(resourcePath) ? indexHtml() : null;
        }

        /** "api/..." değil ve nokta içermiyor ("coach", "reports"): React sayfası. "app.js" gibi eksik dosyalar 404 kalır. */
        static boolean isClientRoute(String path) {
            return !(path.equals("api") || path.startsWith("api/")) && !path.contains(".");
        }

        Resource indexHtml() {
            Resource index = new ClassPathResource(STATIC_DIR + "index.html");
            return index.exists() ? index : null;
        }
    }
}
