package cfbd.co.sgt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import cfbd.co.sgt.service.CorreoService;

/**
 * Cambio de contraseña del propio usuario (mejora 2026-11-12): con la
 * contraseña actual o con un código enviado a su correo. Cada prueba usa un
 * usuario nuevo creado por el Administrador, para no tocar los sembrados.
 */
@SpringBootTest(properties = {
        "app.rate-limit.requests-per-minute=5000",
        "app.rate-limit.auth-requests-per-minute=1000"
})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CambioPasswordIntegrationTest {

    private static final String INICIAL = "ClaveInicial123";
    private static final String NUEVA = "ClaveNueva456";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CorreoService correoService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.seed.default-password}")
    private String seedPassword;

    private String tokenAdministrador;
    private String email;
    private String idUsuario;
    private String token;

    @BeforeAll
    void loginAdministrador() throws Exception {
        tokenAdministrador = login("administrador1@cfbd.co", seedPassword, status().isOk());
    }

    @BeforeEach
    void crearUsuario() throws Exception {
        reset(correoService);
        when(correoService.correoHabilitado()).thenReturn(true);
        JsonNode roles = json(perform(get("/api/roles"), tokenAdministrador, null, status().isOk()));
        String idCliente = null;
        for (JsonNode rol : roles) {
            if (rol.get("nombre").asText().equals("Cliente")) {
                idCliente = rol.get("id_rol").asText();
            }
        }
        email = "cambio-pass-" + UUID.randomUUID() + "@sgt.com";
        JsonNode creado = json(perform(post("/api/usuarios"), tokenAdministrador, Map.of(
                "email", email, "nombres", "Cambio", "apellidos", "Password",
                "id_rol", idCliente, "password", INICIAL), status().isCreated()));
        idUsuario = creado.get("id_usuario").asText();
        token = login(email, INICIAL, status().isOk());
    }

    @AfterEach
    void eliminarUsuario() throws Exception {
        perform(delete("/api/usuarios/" + idUsuario), tokenAdministrador, null, status().isOk());
    }

    @Test
    void conLaContrasenaActualCorrecta() throws Exception {
        cambiar(Map.of("metodo", "PASSWORD_ACTUAL", "password_actual", "Incorrecta999", "password_nueva", NUEVA),
                status().isBadRequest());
        login(email, NUEVA, status().isUnauthorized());

        cambiar(Map.of("metodo", "PASSWORD_ACTUAL", "password_actual", INICIAL, "password_nueva", NUEVA),
                status().isOk());
        login(email, INICIAL, status().isUnauthorized());
        login(email, NUEVA, status().isOk());
        verify(correoService, org.mockito.Mockito.timeout(5000)).enviar(eq(List.of(email)), anyString(),
                eq("password-cambiada"), anyMap());
    }

    @Test
    void conCodigoEnviadoAlCorreoDeLaCuenta() throws Exception {
        MvcResult enviado = perform(post("/api/auth/password/codigo"), token, null, status().isAccepted());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> variables = ArgumentCaptor.forClass(Map.class);
        // El código va al correo de la cuenta autenticada.
        verify(correoService).enviarAhora(eq(email), anyString(), eq("codigo-verificacion"), variables.capture());
        String codigo = (String) variables.getValue().get("codigo");
        String tokenVerificacion = json(enviado).get("token_verificacion").asText();

        String incorrecto = codigo.equals("000000") ? "111111" : "000000";
        cambiar(conCodigo(tokenVerificacion, incorrecto), status().isBadRequest());
        cambiar(conCodigo(tokenVerificacion, codigo), status().isOk());
        login(email, NUEVA, status().isOk());
    }

    @Test
    void rechazaTokenDeRegistroOtraCuentaYMismaContrasena() throws Exception {
        // Un token emitido para registrarse no sirve para cambiar la contraseña.
        MvcResult registro = perform(post("/api/auth/registro/codigo"), null, Map.of("email", email), status().isAccepted());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> variables = ArgumentCaptor.forClass(Map.class);
        verify(correoService).enviarAhora(eq(email), anyString(), eq("codigo-verificacion"), variables.capture());
        String codigoRegistro = (String) variables.getValue().get("codigo");
        cambiar(conCodigo(json(registro).get("token_verificacion").asText(), codigoRegistro), status().isBadRequest());

        // Código válido de otra cuenta (administrador1) → no sirve para esta.
        reset(correoService);
        MvcResult ajeno = perform(post("/api/auth/password/codigo"), tokenAdministrador, null, status().isAccepted());
        verify(correoService).enviarAhora(eq("administrador1@cfbd.co"), anyString(), eq("codigo-verificacion"),
                variables.capture());
        cambiar(conCodigo(json(ajeno).get("token_verificacion").asText(), (String) variables.getValue().get("codigo")),
                status().isBadRequest());

        // La nueva debe ser distinta de la actual; sin token → 401.
        cambiar(Map.of("metodo", "PASSWORD_ACTUAL", "password_actual", INICIAL, "password_nueva", INICIAL),
                status().isBadRequest());
        mockMvc.perform(put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("metodo", "PASSWORD_ACTUAL", "password_actual", INICIAL, "password_nueva", NUEVA))))
                .andExpect(status().isUnauthorized());
        login(email, INICIAL, status().isOk());
    }

    @Test
    void olvideMiContrasenaConCodigoDesdeElLogin() throws Exception {
        MvcResult enviado = perform(post("/api/auth/password/recuperar/codigo"), null, Map.of("email", email.toUpperCase()),
                status().isAccepted());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> variables = ArgumentCaptor.forClass(Map.class);
        verify(correoService).enviar(eq(List.of(email)), anyString(), eq("codigo-verificacion"), variables.capture());
        String codigo = (String) variables.getValue().get("codigo");
        String tokenVerificacion = json(enviado).get("token_verificacion").asText();

        String incorrecto = codigo.equals("000000") ? "111111" : "000000";
        recuperar(tokenVerificacion, incorrecto, status().isBadRequest());
        // Un token de cambio de contraseña (con sesión) no sirve para recuperar.
        reset(correoService);
        when(correoService.correoHabilitado()).thenReturn(true);
        MvcResult conSesion = perform(post("/api/auth/password/codigo"), token, null, status().isAccepted());
        verify(correoService).enviarAhora(eq(email), anyString(), eq("codigo-verificacion"), variables.capture());
        recuperar(json(conSesion).get("token_verificacion").asText(), (String) variables.getValue().get("codigo"),
                status().isBadRequest());

        recuperar(tokenVerificacion, codigo, status().isOk());
        login(email, INICIAL, status().isUnauthorized());
        login(email, NUEVA, status().isOk());
    }

    @Test
    void recuperacionNoRevelaSiElCorreoExiste() throws Exception {
        String inexistente = "nadie-" + UUID.randomUUID() + "@sgt.com";
        MvcResult respuesta = perform(post("/api/auth/password/recuperar/codigo"), null, Map.of("email", inexistente),
                status().isAccepted());
        assertThat(json(respuesta).get("token_verificacion").asText()).isNotBlank();
        verify(correoService, never()).enviar(anyCollection(), anyString(), eq("codigo-verificacion"), anyMap());
        // Ningún código sirve para una cuenta inexistente: mismo 400 que un código incorrecto.
        recuperar(json(respuesta).get("token_verificacion").asText(), "123456", status().isBadRequest());

        when(correoService.correoHabilitado()).thenReturn(false);
        perform(post("/api/auth/password/recuperar/codigo"), null, Map.of("email", email), status().isServiceUnavailable());
    }

    // ---------- Helpers ----------

    private void recuperar(String tokenVerificacion, String codigo, ResultMatcher esperado) throws Exception {
        perform(post("/api/auth/password/recuperar"), null, Map.of("token_verificacion", tokenVerificacion,
                "codigo", codigo, "password_nueva", NUEVA), esperado);
    }

    private Map<String, Object> conCodigo(String tokenVerificacion, String codigo) {
        Map<String, Object> body = new HashMap<>();
        body.put("metodo", "CODIGO");
        body.put("token_verificacion", tokenVerificacion);
        body.put("codigo", codigo);
        body.put("password_nueva", NUEVA);
        return body;
    }

    private void cambiar(Map<String, Object> body, ResultMatcher esperado) throws Exception {
        perform(put("/api/auth/password"), token, body, esperado);
    }

    private String login(String correo, String password, ResultMatcher esperado) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("email", correo, "password", password))))
                .andExpect(esperado).andReturn();
        JsonNode accessToken = result.getResponse().getStatus() == 200 ? json(result).get("accessToken") : null;
        return accessToken == null ? null : accessToken.asText();
    }

    private MvcResult perform(MockHttpServletRequestBuilder builder, String bearer, Object body, ResultMatcher esperado)
            throws Exception {
        if (bearer != null) {
            builder.header("Authorization", "Bearer " + bearer);
        }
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
