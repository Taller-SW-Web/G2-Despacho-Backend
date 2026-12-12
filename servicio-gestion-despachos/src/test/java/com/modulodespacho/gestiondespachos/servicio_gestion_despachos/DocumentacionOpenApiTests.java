package com.modulodespacho.gestiondespachos.servicio_gestion_despachos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Genera OpenAPI desde controladores reales con Flyway/PostGIS desechables; no llama a proveedores. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        properties = {
            "springdoc.api-docs.enabled=true",
            "scalar.enabled=true",
            "spring.flyway.enabled=true",
            "spring.jpa.hibernate.ddl-auto=none",
            "despacho.seguridad.url=http://127.0.0.1:1",
            "despacho.gateway.url-publica=https://gateway.example.test",
            "despacho.documentacion.url-interna=http://gestion.interna.test:8081",
            "despacho.programacion.recuperacion-habilitada=false",
            "despacho.recepcion.procesador-habilitado=false",
            "despacho.rabbitmq.habilitado=false",
            "despacho.demo.sin-autenticacion=false"
        })
@AutoConfigureMockMvc
class DocumentacionOpenApiTests {
    @Autowired MockMvc http;
    @Autowired JsonMapper json;
    @Autowired JdbcClient sql;
    @MockitoBean JwtDecoder decodificador;

    @Test
    void losDocumentosPublicosSeparanAdministracionDeIntegracionYExcluyenInternas()
            throws Exception {
        JsonNode general = documento("", "gestion-publica");
        JsonNode administracion = documento("/administracion", "gestion-administracion");
        JsonNode integraciones = documento("/integraciones", "gestion-integraciones");
        for (JsonNode api : new JsonNode[] {general, administracion, integraciones}) {
            assertThat(api.path("paths").size()).isPositive();
            for (String ruta : api.path("paths").propertyNames())
                assertThat(ruta).startsWith("/api/v1/");
            assertThat(api.path("servers").get(0).path("url").asText())
                    .isEqualTo("https://gateway.example.test");
        }
        assertThat(administracion.path("paths").has("/api/v1/despachos")).isFalse();
        assertThat(integraciones.path("paths").has("/api/v1/despachos/simulaciones")).isFalse();
        assertThat(administracion.path("paths").has("/api/v1/despachos/simulaciones")).isTrue();
        assertThat(integraciones.path("paths").size()).isEqualTo(4);
        JsonNode creacion = integraciones.path("paths").path("/api/v1/despachos").path("post");
        assertThat(creacion.path("tags").get(0).asText())
                .isEqualTo("Gestión · F-02 · Integración · Ventas");
        assertThat(creacion.path("requestBody").path("required").asBoolean()).isTrue();
        assertThat(creacion.path("responses").has("201")).isTrue();
        assertThat(creacion.path("responses").path("201").path("headers").has("Location")).isTrue();
        assertThat(
                        creacion.path("responses")
                                .path("401")
                                .path("content")
                                .has("application/problem+json"))
                .isTrue();
        assertThat(
                        integraciones
                                .path("components")
                                .path("schemas")
                                .path("SolicitudRecepcion")
                                .path("properties")
                                .has("lineas"))
                .isTrue();
        // F-02 publica el detalle para el gestor, no para los consumidores de integración.
        String rutaDetalle = "/api/v1/despachos/{idDespacho}";
        assertThat(general.path("paths").has(rutaDetalle)).isTrue();
        assertThat(
                        administracion
                                .path("paths")
                                .path(rutaDetalle)
                                .path("get")
                                .path("responses")
                                .has("200"))
                .isTrue();
        assertThat(integraciones.path("paths").has(rutaDetalle)).isFalse();
        assertThat(general.path("components").path("schemas").has("SolicitudTransicion")).isFalse();
        JsonNode cotizacion =
                integraciones.path("components").path("schemas").path("SolicitudCotizacion");
        assertThat(cotizacion.path("required").toString()).contains("destino");
        assertThat(cotizacion.path("properties").path("lineas").path("minItems").asInt())
                .isEqualTo(1);
    }

    @Test
    void scalarOfreceLosGruposPublicosYLasApisDeNegocioSiguenProtegidas() throws Exception {
        http.perform(get("/scalar"))
                .andExpect(status().isOk())
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.containsString(
                                                "/v3/api-docs/administracion")))
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.containsString(
                                                "/v3/api-docs/integraciones")))
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.not(
                                                org.hamcrest.Matchers.containsString(
                                                        "/v3/api-docs/interna"))));
        http.perform(get("/v3/api-docs/interna")).andExpect(status().isNotFound());
        http.perform(get("/api/v1/despachos/pendientes")).andExpect(status().isUnauthorized());
        http.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
        http.perform(get("/scalar/scalar.js")).andExpect(status().isOk());
    }

    @Test
    void recepcionDocumentaElSelloObligatorioYLaRespuestaAsincrona() throws Exception {
        JsonNode api = documento("/administracion", "gestion-administracion");
        JsonNode recepcion =
                api.path("paths")
                        .path("/api/v1/despachos/{idDespacho}/recepcion-centro")
                        .path("post");
        assertThat(recepcion.path("responses").has("202")).isTrue();
        assertThat(recepcion.path("responses").has("200")).isFalse();
        JsonNode esquema = api.path("components").path("schemas").path("RecepcionCentro");
        assertThat(esquema.path("required").toString())
                .contains("selloIntacto", "idIncidencia", "versionDespacho");
        assertThat(esquema.path("properties").path("selloIntacto").path("type").asText())
                .isEqualTo("boolean");
    }

    @Test
    void distritosYGeometriasTienenCuerposYFiltrosExplicitos() throws Exception {
        JsonNode api = documento("/administracion", "gestion-administracion");
        JsonNode distrito = api.path("paths").path("/api/v1/distritos");
        assertThat(distrito.path("post").path("requestBody").toString()).contains("NuevoDistrito");
        assertThat(distrito.path("post").path("responses").has("201")).isTrue();
        assertThat(distrito.path("get").path("parameters").toString())
                .contains("nombre", "estado")
                .doesNotContain("parametros");
        assertThat(
                        api.path("components")
                                .path("schemas")
                                .path("NuevoDistrito")
                                .path("properties")
                                .has("versionDistrito"))
                .isFalse();
        assertThat(
                        api.path("components")
                                .path("schemas")
                                .path("EditarDistrito")
                                .path("required")
                                .toString())
                .contains("versionDistrito");
        assertThat(
                        api.path("paths")
                                .path("/api/v1/distritos/geometrias/validaciones")
                                .path("post")
                                .path("requestBody")
                                .toString())
                .contains("ValidarGeometrias");
        JsonNode esquemas = api.path("components").path("schemas");
        assertThat(
                        esquemas.path("ColeccionGeoJson")
                                .path("properties")
                                .path("features")
                                .path("minItems")
                                .asInt())
                .isEqualTo(1);
        assertThat(
                        esquemas.path("ColeccionGeoJsonVista")
                                .path("properties")
                                .path("features")
                                .has("minItems"))
                .isFalse();
        assertThat(
                        esquemas.path("ColeccionGeoJsonVista")
                                .path("properties")
                                .path("features")
                                .path("items")
                                .path("properties")
                                .path("geometry")
                                .path("anyOf")
                                .toString())
                .contains("null");
        assertThat(
                        esquemas.path("InformeGeometrias")
                                .path("properties")
                                .path("validacionId")
                                .path("type")
                                .toString())
                .contains("string", "null");
    }

    @Test
    void lasMigracionesReconstruyenElCatalogoDocumentadoEnUnaBaseDesechable() throws Exception {
        var tablas =
                sql.sql(
                                "SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE' AND table_name <> 'flyway_schema_history' ORDER BY table_name")
                        .query(String.class)
                        .list();
        assertThat(tablas).hasSize(26);
        assertThat(
                        sql.sql(
                                        "SELECT count(*) FROM flyway_schema_history WHERE success AND version IS NOT NULL")
                                .query(Long.class)
                                .single())
                .isEqualTo(13);
        var columnas =
                sql.sql(
                                "SELECT table_name || '.' || column_name || ':' || data_type || ':' || is_nullable FROM information_schema.columns WHERE table_schema='public' ORDER BY table_name, ordinal_position")
                        .query(String.class)
                        .list();
        var indices =
                sql.sql(
                                "SELECT indexdef FROM pg_indexes WHERE schemaname='public' ORDER BY indexname")
                        .query(String.class)
                        .list();
        Files.createDirectories(Path.of("target", "openapi"));
        Files.writeString(
                Path.of("target", "openapi", "gestion-esquema-local.json"),
                json.writerWithDefaultPrettyPrinter()
                        .writeValueAsString(
                                Map.of(
                                        "tablas",
                                        tablas,
                                        "columnas",
                                        columnas,
                                        "indices",
                                        indices)));
    }

    private JsonNode documento(String grupo, String nombre) throws Exception {
        String contenido =
                http.perform(get("/v3/api-docs" + grupo))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        Path destino = Path.of("target", "openapi");
        Files.createDirectories(destino);
        JsonNode api = json.readTree(contenido);
        verificarReferencias(api, api);
        Files.writeString(
                destino.resolve(nombre + ".json"),
                json.writerWithDefaultPrettyPrinter().writeValueAsString(api));
        return api;
    }

    private void verificarReferencias(JsonNode raiz, JsonNode nodo) {
        if (nodo.isObject()) {
            if (nodo.has("$ref")) {
                String referencia = nodo.path("$ref").asText();
                if (referencia.startsWith("#/"))
                    assertThat(raiz.at(referencia.substring(1)).isMissingNode())
                            .as("Referencia OpenAPI resoluble: %s", referencia)
                            .isFalse();
            }
            nodo.properties().forEach(entrada -> verificarReferencias(raiz, entrada.getValue()));
        } else if (nodo.isArray()) nodo.forEach(valor -> verificarReferencias(raiz, valor));
    }

    @Nested
    @TestPropertySource(properties = {"springdoc.api-docs.enabled=false", "scalar.enabled=false"})
    class DocumentacionDeshabilitada {
        @Test
        @WithMockUser(roles = "GESTOR_DESPACHO")
        void niScalarNiOpenApiSonAccesiblesCuandoSeDeshabilitan() throws Exception {
            http.perform(get("/scalar")).andExpect(status().isForbidden());
            http.perform(get("/v3/api-docs")).andExpect(status().isForbidden());
        }
    }

    @Nested
    @ActiveProfiles("documentacion-interna")
    class DocumentacionInterna {
        @Test
        void elPerfilInternoTieneSuServidorYNoContaminaElDocumentoPublico() throws Exception {
            JsonNode interna = documento("/interna", "gestion-interna");
            assertThat(interna.path("paths").size()).isEqualTo(2);
            for (String ruta : interna.path("paths").propertyNames())
                assertThat(ruta).startsWith("/internal/v1/");
            assertThat(interna.path("servers").get(0).path("url").asText())
                    .isEqualTo("http://gestion.interna.test:8081");
            JsonNode general = documento("", "gestion-publica");
            for (String ruta : general.path("paths").propertyNames())
                assertThat(ruta).startsWith("/api/v1/");
        }
    }
}
