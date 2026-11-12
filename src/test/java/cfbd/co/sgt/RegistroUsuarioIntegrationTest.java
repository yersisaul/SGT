package cfbd.co.sgt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import cfbd.co.sgt.service.CorreoService;

/**
 * Registro desde el login con verificación de correo sin estado (mejora
 * 2026-11-12) y destinatarios configurables de los correos por hito.
 */
@SpringBootTest(properties = {
        "app.rate-limit.requests-per-minute=5000",
        "app.rate-limit.auth-requests-per-minute=1000"
})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RegistroUsuarioIntegrationTest {

    private static final String PASSWORD = "ClaveSegura123";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CorreoService correoService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.seed.default-password}")
    private String seedPassword;

    private String tokenAdministrador;
    private String tokenCliente;
    private final List<String> creados = new ArrayList<>();

    @BeforeAll
    void login() throws Exception {
        tokenAdministrador = login("administrador1@cfbd.co", seedPassword, status().isOk());
        tokenCliente = login("cliente1@cfbd.co", seedPassword, status().isOk());
    }

    @BeforeEach
    void limpiarMock() {
        reset(correoService);
    }

    @Test
    void correoExternoQuedaPendienteYAvisaALosRolesConfigurados() throws Exception {
        String email = "externo-" + UUID.randomUUID() + "@gmail.com";
        Verificacion verificacion = pedirCodigo(email);

        JsonNode respuesta = registrar(datos(verificacion.token(), verificacion.codigo()), status().isCreated());
        creados.add(email);
        assertThat(respuesta.get("estado").asText()).isEqualTo("PENDIENTE_APROBACION");
        assertThat(respuesta.get("mensaje").asText()).contains("espera de aprobación");

        MvcResult bloqueado = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isForbidden()).andReturn();
        assertThat(bloqueado.getResponse().getContentAsString()).contains("Comunícate con el Administrador");

        JsonNode pendiente = buscar(json(perform(get("/api/usuarios?habilitado=false"), tokenAdministrador, null,
                status().isOk())), email);
        assertThat(pendiente.get("nombre_rol").asText()).isEqualTo("Cliente");

        ArgumentCaptor<Collection<String>> destinatarios = ArgumentCaptor.forClass(Collection.class);
        verify(correoService, timeout(5000)).enviar(destinatarios.capture(), anyString(), eq("usuario-registrado"), anyMap());
        // Rol Administrador por defecto en REGISTRO_USUARIO (en Coolify, Jefatura).
        assertThat(destinatarios.getValue()).contains("administrador1@cfbd.co");
    }

    @Test
    void correoDeLaOrganizacionQuedaActivoComoOperaciones() throws Exception {
        String email = "interno-" + UUID.randomUUID().toString().substring(0, 8) + "@CFBD.co";
        Verificacion verificacion = pedirCodigo(email);

        JsonNode respuesta = registrar(datos(verificacion.token(), " " + verificacion.codigo() + " "), status().isCreated());
        String normalizado = email.toLowerCase();
        creados.add(normalizado);
        assertThat(respuesta.get("estado").asText()).isEqualTo("ACTIVA");

        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", normalizado, "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn();
        assertThat(json(result).get("user").get("role").asText()).isEqualTo("Operaciones");
    }

    @Test
    void rechazaCodigoIncorrectoTokenAlteradoYCorreoYaRegistrado() throws Exception {
        Verificacion verificacion = pedirCodigo("otro-" + UUID.randomUUID() + "@gmail.com");
        String incorrecto = verificacion.codigo().equals("000000") ? "111111" : "000000";
        registrar(datos(verificacion.token(), incorrecto), status().isBadRequest());

        String alterado = verificacion.token().substring(0, verificacion.token().length() - 2) + "xx";
        registrar(datos(alterado, verificacion.codigo()), status().isBadRequest());
        registrar(datos(verificacion.token(), "12ab56"), status().isBadRequest());

        // Un token de acceso no sirve como token de verificación (otra clave).
        registrar(datos(tokenAdministrador, verificacion.codigo()), status().isBadRequest());

        // Correo con cuenta: el código se envía igual (no revela que existe)
        // y solo con el código correcto se informa el conflicto.
        Verificacion existente = pedirCodigo("Cliente1@cfbd.co");
        registrar(datos(existente.token(), existente.codigo()), status().isConflict());
        login("cliente1@cfbd.co", seedPassword, status().isOk());
    }

    @Test
    void sinCorreoDisponibleResponde503() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "sin correo"))
                .when(correoService).enviarAhora(anyString(), anyString(), anyString(), anyMap());
        mockMvc.perform(post("/api/auth/registro/codigo").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", "x-" + UUID.randomUUID() + "@gmail.com"))))
                .andExpect(status().isServiceUnavailable());
        mockMvc.perform(post("/api/auth/registro/codigo").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", "no-es-email"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void destinatariosSeConfiguranYLaNuevaSolicitudLosUsa() throws Exception {
        JsonNode configuracion = json(perform(get("/api/configuracion/notificaciones"), tokenAdministrador, null,
                status().isOk()));
        perform(get("/api/configuracion/notificaciones"), tokenCliente, null, status().isForbidden());
        assertThat(configuracion.get("eventos")).hasSize(3);

        JsonNode nuevaSolicitud = evento(configuracion, "NUEVA_SOLICITUD");
        List<String> originales = new ArrayList<>();
        nuevaSolicitud.get("roles").forEach(rol -> originales.add(rol.get("id_rol").asText()));
        String idOperaciones = idRol(configuracion, "Operaciones");
        try {
            JsonNode actualizada = json(perform(put("/api/configuracion/notificaciones"), tokenAdministrador,
                    Map.of("eventos", List.of(Map.of("evento", "NUEVA_SOLICITUD", "id_roles", List.of(idOperaciones)))),
                    status().isOk()));
            JsonNode roles = evento(actualizada, "NUEVA_SOLICITUD").get("roles");
            assertThat(roles).hasSize(1);
            assertThat(roles.get(0).get("nombre").asText()).isEqualTo("Operaciones");
            perform(put("/api/configuracion/notificaciones"), tokenCliente,
                    Map.of("eventos", List.of(Map.of("evento", "NUEVA_SOLICITUD", "id_roles", List.of()))),
                    status().isForbidden());

            JsonNode activos = json(perform(get("/api/activos"), tokenCliente, null, status().isOk()));
            clearInvocations(correoService);
            JsonNode solicitud = json(perform(post("/api/solicitudes"), tokenCliente, Map.of(
                    "id_activo", activos.get(0).get("id_activo").asText(),
                    "prioridad", "Baja",
                    // Más de 255 caracteres: antes fallaba la validación (mejora 2026-11-12).
                    "descripcion", "Detalle extenso. ".repeat(400)), status().isCreated()));

            ArgumentCaptor<Collection<String>> destinatarios = ArgumentCaptor.forClass(Collection.class);
            verify(correoService, timeout(5000)).enviar(destinatarios.capture(), anyString(), eq("solicitud-nueva"), anyMap());
            assertThat(destinatarios.getValue()).contains("operaciones1@cfbd.co").doesNotContain("despachador1@cfbd.co");

            perform(delete("/api/solicitudes/" + solicitud.get("id_solicitud").asText()), tokenAdministrador, null,
                    status().is2xxSuccessful());
        } finally {
            perform(put("/api/configuracion/notificaciones"), tokenAdministrador,
                    Map.of("eventos", List.of(Map.of("evento", "NUEVA_SOLICITUD", "id_roles", originales))),
                    status().isOk());
        }
    }

    @Test
    void descripcionSobreElLimiteSeRechaza() throws Exception {
        JsonNode activos = json(perform(get("/api/activos"), tokenCliente, null, status().isOk()));
        perform(post("/api/solicitudes"), tokenCliente, Map.of(
                "id_activo", activos.get(0).get("id_activo").asText(),
                "prioridad", "Baja",
                "descripcion", "x".repeat(10_001)), status().isBadRequest());
    }

    @AfterAll
    void eliminarCreados() throws Exception {
        JsonNode usuarios = json(perform(get("/api/usuarios"), tokenAdministrador, null, status().isOk()));
        for (String email : creados) {
            JsonNode usuario = buscar(usuarios, email);
            if (usuario != null) {
                perform(delete("/api/usuarios/" + usuario.get("id_usuario").asText()), tokenAdministrador, null,
                        status().isOk());
            }
        }
    }

    // ---------- Helpers ----------

    private record Verificacion(String token, String codigo) {
    }

    @SuppressWarnings("unchecked")
    private Verificacion pedirCodigo(String email) throws Exception {
        clearInvocations(correoService);
        MvcResult result = mockMvc.perform(post("/api/auth/registro/codigo").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email))))
                .andExpect(status().isAccepted()).andReturn();
        JsonNode body = json(result);
        assertThat(body.get("expira_en_segundos").asLong()).isEqualTo(300);
        ArgumentCaptor<Map<String, Object>> variables = ArgumentCaptor.forClass(Map.class);
        verify(correoService).enviarAhora(eq(email.toLowerCase()), anyString(), eq("codigo-verificacion"),
                variables.capture());
        String codigo = (String) variables.getValue().get("codigo");
        assertThat(codigo).matches("\\d{6}");
        // El token no lleva el código en claro.
        assertThat(body.get("token_verificacion").asText()).doesNotContain(codigo);
        return new Verificacion(body.get("token_verificacion").asText(), codigo);
    }

    private Map<String, Object> datos(String token, String codigo) {
        Map<String, Object> body = new HashMap<>();
        body.put("token_verificacion", token);
        body.put("codigo", codigo);
        body.put("nombres", "Registro");
        body.put("apellidos", "Login");
        body.put("password", PASSWORD);
        return body;
    }

    private JsonNode registrar(Map<String, Object> body, ResultMatcher esperado) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(body)))
                .andExpect(esperado).andReturn();
        return json(result);
    }

    private JsonNode evento(JsonNode configuracion, String evento) {
        for (JsonNode nodo : configuracion.get("eventos")) {
            if (nodo.get("evento").asText().equals(evento)) {
                return nodo;
            }
        }
        throw new AssertionError("Falta el evento " + evento);
    }

    private String idRol(JsonNode configuracion, String nombre) {
        for (JsonNode rol : configuracion.get("roles_disponibles")) {
            if (rol.get("nombre").asText().equals(nombre)) {
                return rol.get("id_rol").asText();
            }
        }
        throw new AssertionError("Falta el rol " + nombre);
    }

    private String login(String email, String password, ResultMatcher esperado) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", email, "password", password))))
                .andExpect(esperado).andReturn();
        JsonNode token = result.getResponse().getStatus() == 200 ? json(result).get("accessToken") : null;
        return token == null ? null : token.asText();
    }

    private JsonNode buscar(JsonNode usuarios, String email) {
        for (JsonNode usuario : usuarios) {
            if (usuario.get("email").asText().equals(email)) {
                return usuario;
            }
        }
        return null;
    }

    private MvcResult perform(MockHttpServletRequestBuilder builder, String token, Object body, ResultMatcher esperado)
            throws Exception {
        builder.header("Authorization", "Bearer " + token);
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(toJson(body));
        }
        return mockMvc.perform(builder).andExpect(esperado).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        String contenido = result.getResponse().getContentAsString();
        return contenido.isBlank() ? objectMapper.createObjectNode() : objectMapper.readTree(contenido);
    }

    private String toJson(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }
}
