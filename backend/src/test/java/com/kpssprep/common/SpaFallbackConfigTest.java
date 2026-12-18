package com.kpssprep.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SpaFallbackConfigTest {

    @Test
    void reactSayfalariIndexHtmlAlir() {
        assertThat(SpaFallbackConfig.SpaResolver.isClientRoute("")).isTrue();
        assertThat(SpaFallbackConfig.SpaResolver.isClientRoute("coach")).isTrue();
        assertThat(SpaFallbackConfig.SpaResolver.isClientRoute("reports")).isTrue();
    }

    @Test
    void apiVeEksikDosyalar404Kalir() {
        assertThat(SpaFallbackConfig.SpaResolver.isClientRoute("api")).isFalse();
        assertThat(SpaFallbackConfig.SpaResolver.isClientRoute("api/olmayan")).isFalse();
        assertThat(SpaFallbackConfig.SpaResolver.isClientRoute("assets/eksik.js")).isFalse();
    }

    @Test
    void apiIleBaslayanAmaApiOlmayanSayfaEtkilenmez() {
        assertThat(SpaFallbackConfig.SpaResolver.isClientRoute("apikey")).isTrue();
    }
}
