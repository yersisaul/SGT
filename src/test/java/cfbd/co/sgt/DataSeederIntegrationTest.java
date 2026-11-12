package cfbd.co.sgt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import cfbd.co.sgt.config.DataSeeder;
import cfbd.co.sgt.model.Usuario;
import cfbd.co.sgt.repository.UsuarioRepository;

/**
 * Incidente 2026-11-12: en producción el seeder abortó el arranque con
 * UnexpectedRollbackException. Un usuario sembrado tenía otro correo en la BD
 * (mismos nombres): existsByEmail daba false, crearUsuario lanzaba
 * DuplicateResourceException por nombres y, aunque el seeder la capturaba,
 * la transacción ya estaba marcada rollback-only. El seeder debe volver a
 * ejecutarse sobre una BD con datos sin fallar y sin pisarlos.
 */
@SpringBootTest
class DataSeederIntegrationTest {

    private static final String EMAIL_SEMBRADO = "ldesposorio@cfbd.co";
    private static final String EMAIL_EDITADO = "ldesposorio.editado@cfbd.co";

    @Autowired
    private DataSeeder dataSeeder;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    void reejecutarConUsuarioSembradoEditadoNoFallaNiLoDuplica() {
        Usuario usuario = usuarioRepository.findByEmail(EMAIL_SEMBRADO).orElseThrow();
        String nombres = usuario.getNombres();
        usuario.setEmail(EMAIL_EDITADO);
        usuarioRepository.save(usuario);
        try {
            assertThatCode(() -> dataSeeder.run(null)).doesNotThrowAnyException();
            assertThat(usuarioRepository.existsByEmail(EMAIL_SEMBRADO)).isFalse();
            Usuario editado = usuarioRepository.findByEmail(EMAIL_EDITADO).orElseThrow();
            assertThat(editado.getNombres()).isEqualTo(nombres);
        } finally {
            Usuario restaurar = usuarioRepository.findByEmail(EMAIL_EDITADO).orElseThrow();
            restaurar.setEmail(EMAIL_SEMBRADO);
            usuarioRepository.save(restaurar);
        }
    }
}
