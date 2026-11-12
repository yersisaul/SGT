package cfbd.co.sgt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Observaciones 2026-11-12: bitácora de atención de la OT, adjunto de origen
 * visible desde la OT, borrado lógico en cascada de ST/RQ/OT y borrado lógico
 * con anonimización de usuarios.
 */
@SpringBootTest(properties = {
        "app.rate-limit.requests-per-minute=5000",
        "app.rate-limit.auth-requests-per-minute=1000"
})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EliminacionYNotasIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.seed.default-password}")
    private String seedPassword;

    private String tokenCliente;
    private String tokenDespachador;
    private String tokenAdministrador;
    private UUID idActivo;
    private UUID idEspecialidad;
    private UUID idRolCliente;
    private final Map<String, UUID> estados = new HashMap<>();

    @BeforeAll
    void preparar() throws Exception {
        tokenCliente = login("cliente1@cfbd.co", seedPassword);
        tokenDespachador = login("despachador1@cfbd.co", seedPassword);
        tokenAdministrador = login("administrador1@cfbd.co", seedPassword);
        idEspecialidad = UUID.fromString(ok(get("/api/especialidades"), tokenAdministrador).get(0)
                .get("id_especialidad").asText());
        idActivo = UUID.fromString(ok(get("/api/activos"), tokenCliente).get(0).get("id_activo").asText());
        for (JsonNode estado : ok(get("/api/estados"), tokenAdministrador)) {
            estados.put(estado.get("nombre").asText(), UUID.fromString(estado.get("id_estado").asText()));
        }
        for (JsonNode rol : ok(get("/api/roles"), tokenAdministrador)) {
            if ("Cliente".equals(rol.get("nombre").asText())) {
                idRolCliente = UUID.fromString(rol.get("id_rol").asText());
            }
        }
    }

    @Test
    void laOtMuestraElAdjuntoDeLaSolicitudYGuardaUnaBitacora() throws Exception {
        UUID idSolicitud = crearSolicitud(tokenCliente, "Con adjunto");
        mockMvc.perform(multipart("/api/archivos/solicitudes/" + idSolicitud)
                        .file(new MockMultipartFile("file", "evidencia.pdf", "application/pdf",
                                "%PDF-1.4\n%%EOF".getBytes(StandardCharsets.US_ASCII)))
                        .header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isOk());
        UUID idOrden = generarOrden(idSolicitud);

        JsonNode orden = ok(get("/api/ordenes/" + idOrden), tokenAdministrador);
        String url = orden.get("url_adjunto_solicitud").asText();
        assertThat(url).isEqualTo("/api/archivos/ordenes/" + idOrden + "/adjunto-solicitud");
        assertThat(orden.get("url_adjunto_requerimiento").isNull()).isTrue();
        perform(get(url), tokenAdministrador, null, status().isOk());
        perform(get("/api/archivos/ordenes/" + idOrden + "/adjunto-requerimiento"), tokenAdministrador, null,
                status().isNotFound());

        // Bitácora: el Cliente la lee pero no escribe; texto vacío -> 400.
        perform(post("/api/ordenes/" + idOrden + "/notas"), tokenCliente, Map.of("texto", "x"), status().isForbidden());
        perform(post("/api/ordenes/" + idOrden + "/notas"), tokenAdministrador, Map.of("texto", "  "),
                status().isBadRequest());
        JsonNode nota = json(perform(post("/api/ordenes/" + idOrden + "/notas"), tokenAdministrador,
                Map.of("texto", "Se reinició el servicio y se validó con el cliente."), status().isCreated()));
        assertThat(nota.get("nombre_autor").asText()).isNotBlank();
        JsonNode notas = ok(get("/api/ordenes/" + idOrden + "/notas"), tokenCliente);
        assertThat(notas.size()).isEqualTo(1);
        assertThat(notas.get(0).get("texto").asText()).startsWith("Se reinició");
    }

    @Test
    void eliminarUnaSolicitudConHistorialArrastraSuOt() throws Exception {
        UUID idSolicitud = crearSolicitud(tokenCliente, "Para eliminar en cascada");
        UUID idOrden = generarOrden(idSolicitud);
        String numeroOrden = ok(get("/api/ordenes/" + idOrden), tokenAdministrador).get("numeroOrden").asText();

        JsonNode impacto = ok(get("/api/solicitudes/" + idSolicitud + "/impacto-eliminacion"), tokenAdministrador);
        assertThat(impacto.get("ordenes").toString()).contains(numeroOrden);
        assertThat(impacto.get("ordenesAbiertas").toString()).contains(numeroOrden);

        perform(delete("/api/solicitudes/" + idSolicitud), tokenAdministrador, null, status().isNoContent());
        perform(get("/api/solicitudes/" + idSolicitud), tokenAdministrador, null, status().isNotFound());
        perform(get("/api/ordenes/" + idOrden), tokenAdministrador, null, status().isNotFound());
        perform(get("/api/historial-solicitudes?id_solicitud=" + idSolicitud), tokenAdministrador, null,
                status().isNotFound());
        assertThat(ok(get("/api/ordenes"), tokenAdministrador).toString()).doesNotContain(idOrden.toString());
        assertThat(ok(get("/api/solicitudes"), tokenCliente).toString()).doesNotContain(idSolicitud.toString());
        perform(delete("/api/solicitudes/" + idSolicitud), tokenAdministrador, null, status().isNotFound());
    }

    @Test
    void eliminarSoloLaOtDevuelveLaSolicitudAPendiente() throws Exception {
        UUID idSolicitud = crearSolicitud(tokenCliente, "OT a eliminar");
        UUID idOrden = generarOrden(idSolicitud);
        perform(delete("/api/ordenes/" + idOrden), tokenAdministrador, null, status().isNoContent());

        JsonNode solicitud = ok(get("/api/solicitudes/" + idSolicitud), tokenAdministrador);
        assertThat(solicitud.get("id_estado").asText()).isEqualTo(estados.get("Pendiente").toString());
        // Se puede volver a despachar.
        UUID nueva = generarOrden(idSolicitud);
        assertThat(nueva).isNotEqualTo(idOrden);
    }

    @Test
    void eliminarUnUsuarioConRegistrosLoAnonimizaSinRomperSusDatos() throws Exception {
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        String email = "eliminar-" + sufijo + "@example.com";
        String password = "Clave-" + sufijo + "!9a";
        JsonNode creado = json(perform(post("/api/usuarios"), tokenAdministrador, usuario(email, password, sufijo),
                status().isCreated()));
        UUID idUsuario = UUID.fromString(creado.get("id_usuario").asText());
        String tokenNuevo = login(email, password);
        UUID idSolicitud = crearSolicitud(tokenNuevo, "Solicitud de un usuario que será eliminado");

        // Nadie se elimina a sí mismo.
        UUID idAdministrador = null;
        for (JsonNode u : ok(get("/api/usuarios"), tokenAdministrador)) {
            if ("administrador1@cfbd.co".equals(u.get("email").asText())) {
                idAdministrador = UUID.fromString(u.get("id_usuario").asText());
            }
        }
        perform(delete("/api/usuarios/" + idAdministrador), tokenAdministrador, null, status().isConflict());

        perform(delete("/api/usuarios/" + idUsuario), tokenAdministrador, null, status().isOk());
        perform(get("/api/usuarios/" + idUsuario), tokenAdministrador, null, status().isNotFound());
        assertThat(ok(get("/api/usuarios"), tokenAdministrador).toString()).doesNotContain(idUsuario.toString());
        // Su contraseña deja de servir (el JWT ya emitido no se resuelve a un usuario).
        perform(get("/api/solicitudes"), tokenNuevo, null, status().isNotFound());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", password))))
                .andExpect(status().isUnauthorized());

        // Sus datos siguen, con su nombre.
        JsonNode solicitud = ok(get("/api/solicitudes/" + idSolicitud), tokenAdministrador);
        assertThat(solicitud.get("nombre_usuario").asText()).contains("Eliminable" + sufijo);

        // El correo queda libre para una cuenta nueva.
        perform(post("/api/usuarios"), tokenAdministrador, usuario(email, password, sufijo), status().isCreated());
    }

    // ---------- Helpers ----------

    private Map<String, Object> usuario(String email, String password, String sufijo) {
        Map<String, Object> usuario = new HashMap<>();
        usuario.put("email", email);
        usuario.put("password", password);
        usuario.put("nombres", "Eliminable" + sufijo);
        usuario.put("apellidos", "Prueba");
        usuario.put("id_rol", idRolCliente.toString());
        return usuario;
    }

    private UUID crearSolicitud(String token, String descripcion) throws Exception {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id_activo", idActivo.toString());
        payload.put("prioridad", "Baja");
        payload.put("descripcion", descripcion);
        return UUID.fromString(json(perform(post("/api/solicitudes"), token, payload, status().isCreated()))
                .get("id_solicitud").asText());
    }

    private UUID generarOrden(UUID idSolicitud) throws Exception {
        JsonNode orden = json(perform(post("/api/solicitudes/" + idSolicitud + "/generar-orden"), tokenDespachador,
                Map.of("id_especialidad", idEspecialidad.toString()), status().isCreated()));
        return UUID.fromString(orden.get("id_orden").asText());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).get("accessToken").asText();
    }

    private MvcResult perform(MockHttpServletRequestBuilder builder, String token, Object body, ResultMatcher esperado)
            throws Exception {
        builder.header("Authorization", "Bearer " + token);
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(toJson(body));
        }
        return mockMvc.perform(builder).andExpect(esperado).andReturn();
    }

    private JsonNode ok(MockHttpServletRequestBuilder builder, String token) throws Exception {
        return json(perform(builder, token, null, status().isOk()));
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String toJson(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }
}
