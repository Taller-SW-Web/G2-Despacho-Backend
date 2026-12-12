package com.modulodespacho.operacionreparto.servicio_operacion_reparto;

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

@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        properties = {
            "springdoc.api-docs.enabled=true",
            "scalar.enabled=true",
            "spring.flyway.enabled=true",
            "spring.jpa.hibernate.ddl-auto=none",
            "SEGURIDAD_URL=http://127.0.0.1:1",
            "despacho.seguridad.url=http://127.0.0.1:1",
            "despacho.gestion.url=http://127.0.0.1:1",
            "despacho.gateway.url-publica=https://gateway.example.test",
            "despacho.documentacion.url-interna=http://operacion.interna.test:8082",
            "despacho.corte-jornada.habilitado=false",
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
    void losDocumentosPublicosSeparanAdministracionDeCampoYClasificanCadaOperacion()
            throws Exception {
        JsonNode general = documento("", "operacion-publica");
        JsonNode administracion = documento("/administracion", "operacion-administracion");
        JsonNode repartidor = documento("/repartidor", "operacion-repartidor");
        for (JsonNode api : new JsonNode[] {general, administracion, repartidor}) {
            assertThat(api.path("paths").size()).isPositive();
            for (String ruta : api.path("paths").propertyNames())
                assertThat(ruta).startsWith("/api/v1/");
            assertThat(api.path("servers").get(0).path("url").asText())
                    .isEqualTo("https://gateway.example.test");
        }
        assertThat(administracion.path("paths").has("/api/v1/repartidor/mi-ruta")).isFalse();
        assertThat(repartidor.path("paths").has("/api/v1/furgonetas")).isFalse();
        assertThat(
                        repartidor
                                .path("paths")
                                .path("/api/v1/repartidor/jornada")
                                .path("get")
                                .path("tags")
                                .get(0)
                                .asText())
                .isEqualTo("Operación · F-06 · Repartidor · Contexto de jornada");
        assertThat(
                        repartidor
                                .path("paths")
                                .path("/api/v1/repartidor/jornada/cierre")
                                .path("post")
                                .path("tags")
                                .get(0)
                                .asText())
                .isEqualTo("Operación · F-03 · Repartidor · Ruta y entregas");
        assertThat(
                        repartidor
                                .path("paths")
                                .path("/api/v1/repartidor/despachos/{idDespacho}/inicio-traslado")
                                .path("post")
                                .has("requestBody"))
                .isFalse();
        assertThat(
                        administracion
                                .path("paths")
                                .path("/api/v1/repartidores/{id}/vinculacion")
                                .path("put")
                                .path("responses")
                                .has("204"))
                .isTrue();
        assertThat(general.path("components").path("schemas").has("Proyectar")).isFalse();
    }

    @Test
    void scalarOfreceLosGruposYLaDocumentacionNoAbreLasApisDeNegocio() throws Exception {
        http.perform(get("/scalar"))
                .andExpect(status().isOk())
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.containsString(
                                                "/v3/api-docs/repartidor")))
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.not(
                                                org.hamcrest.Matchers.containsString(
                                                        "/v3/api-docs/interna"))));
        http.perform(get("/v3/api-docs/interna")).andExpect(status().isNotFound());
        http.perform(get("/api/v1/repartidor/mi-ruta")).andExpect(status().isUnauthorized());
        http.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
        http.perform(get("/scalar/scalar.js")).andExpect(status().isOk());
    }

    @Test
    void lasMigracionesReconstruyenElCatalogoDocumentadoEnUnaBaseDesechable() throws Exception {
        var tablas =
                sql.sql(
                                "SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE' AND table_name <> 'flyway_schema_history' ORDER BY table_name")
                        .query(String.class)
                        .list();
        assertThat(tablas).hasSize(11);
        assertThat(
                        sql.sql(
                                        "SELECT count(*) FROM flyway_schema_history WHERE success AND version IS NOT NULL")
                                .query(Long.class)
                                .single())
                .isEqualTo(8);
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
                Path.of("target", "openapi", "operacion-esquema-local.json"),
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
        void soloElPerfilInternoPublicaCapacidadConServidorPropio() throws Exception {
            JsonNode interna = documento("/interna", "operacion-interna");
            assertThat(interna.path("paths").size()).isEqualTo(5);
            for (String ruta : interna.path("paths").propertyNames())
                assertThat(ruta).startsWith("/internal/v1/");
            assertThat(interna.path("servers").get(0).path("url").asText())
                    .isEqualTo("http://operacion.interna.test:8082");
            assertThat(
                            interna.path("paths")
                                    .path("/internal/v1/proyecciones/despachos/{id}")
                                    .path("post")
                                    .path("responses")
                                    .path("204")
                                    .has("content"))
                    .isFalse();
            JsonNode general = documento("", "operacion-publica");
            for (String ruta : general.path("paths").propertyNames())
                assertThat(ruta).startsWith("/api/v1/");
        }
    }
}
