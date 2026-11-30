package cl.maestros.usuarios.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.maestros.usuarios.Datos;
import cl.maestros.usuarios.dto.CambioPasswordRequest;
import cl.maestros.usuarios.dto.LoginRequest;
import cl.maestros.usuarios.dto.LoginResponse;
import cl.maestros.usuarios.dto.RegistroRequest;
import cl.maestros.usuarios.dto.UsuarioResponse;
import cl.maestros.usuarios.exception.ApiException;
import cl.maestros.usuarios.model.Usuario;
import cl.maestros.usuarios.repository.RolRepository;
import cl.maestros.usuarios.repository.UsuarioRepository;
import cl.maestros.usuarios.security.JwtService;
import cl.maestros.usuarios.security.UsuarioAutenticado;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

// Pruebas unitarias de AuthService: los repositorios y JwtService se simulan con Mockito (sin base de datos).
// BCrypt es real (costo 4 para que sea rapido) para comprobar que se guarda el hash y no la contrasena.
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private RolRepository roles;
    @Mock
    private JwtService jwt;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private AuthService servicio;

    @BeforeEach
    void preparar() {
        servicio = new AuthService(usuarios, roles, encoder, jwt);
    }

    @Test
    @DisplayName("El registro publico asigna el rol cliente y guarda la contrasena con hash BCrypt")
    void registroAsignaClienteYGuardaHash() {
        // Arrange
        RegistroRequest datos = new RegistroRequest("Ana", "Perez", " Ana@Correo.CL ", "Clave.Segura1", "");
        when(usuarios.existsByCorreo("ana@correo.cl")).thenReturn(false);
        when(roles.findByNombre("cliente")).thenReturn(Optional.of(Datos.rol(4, "cliente")));
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        UsuarioResponse creado = servicio.registrar(datos);

        // Assert
        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        assertEquals("cliente", creado.rol());
        assertEquals("ana@correo.cl", creado.correo());
        assertNotEquals("Clave.Segura1", guardado.getValue().getPasswordHash());
        assertTrue(encoder.matches("Clave.Segura1", guardado.getValue().getPasswordHash()));
    }

    @Test
    @DisplayName("No permite registrar un correo que ya existe (409)")
    void registroConCorreoRepetido() {
        // Arrange
        RegistroRequest datos = new RegistroRequest("Ana", "Perez", "ana@correo.cl", "Clave.Segura1", "");
        when(usuarios.existsByCorreo("ana@correo.cl")).thenReturn(true);

        // Act
        ApiException error = assertThrows(ApiException.class, () -> servicio.registrar(datos));

        // Assert
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("El login correcto entrega el token JWT y los datos del usuario sin el hash")
    void loginCorrecto() {
        // Arrange
        Usuario u = Datos.usuario(4, "cliente@maestros.cl", "cliente", encoder.encode("Clave.Segura1"));
        when(usuarios.findByCorreo("cliente@maestros.cl")).thenReturn(Optional.of(u));
        when(jwt.generar(u)).thenReturn("token-firmado");
        when(jwt.segundosDeVigencia()).thenReturn(7200L);

        // Act
        LoginResponse respuesta = servicio.login(new LoginRequest("cliente@maestros.cl", "Clave.Segura1"));

        // Assert
        assertEquals("token-firmado", respuesta.accessToken());
        assertEquals("Bearer", respuesta.tokenType());
        assertEquals(7200L, respuesta.expiresIn());
        assertEquals("cliente", respuesta.usuario().rol());
    }

    @Test
    @DisplayName("El login con contrasena incorrecta responde 401 y no genera token")
    void loginConContrasenaIncorrecta() {
        // Arrange
        Usuario u = Datos.usuario(4, "cliente@maestros.cl", "cliente", encoder.encode("Clave.Segura1"));
        when(usuarios.findByCorreo("cliente@maestros.cl")).thenReturn(Optional.of(u));

        // Act
        ApiException error = assertThrows(ApiException.class,
                () -> servicio.login(new LoginRequest("cliente@maestros.cl", "Otra.Clave9")));

        // Assert
        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verify(jwt, never()).generar(any());
    }

    @Test
    @DisplayName("Una cuenta desactivada no puede iniciar sesion aunque la contrasena sea correcta")
    void loginCuentaDesactivada() {
        // Arrange
        Usuario u = Datos.usuario(4, "cliente@maestros.cl", "cliente", encoder.encode("Clave.Segura1"));
        u.setActivo(false);
        when(usuarios.findByCorreo("cliente@maestros.cl")).thenReturn(Optional.of(u));

        // Act + Assert
        ApiException error = assertThrows(ApiException.class,
                () -> servicio.login(new LoginRequest("cliente@maestros.cl", "Clave.Segura1")));
        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
    }

    @Test
    @DisplayName("/auth/me rechaza (401) el token de una cuenta que fue desactivada")
    void yoConCuentaDesactivada() {
        // Arrange
        Usuario u = Datos.usuario(4, "cliente@maestros.cl", "cliente", "hash");
        u.setActivo(false);
        when(usuarios.findById(4)).thenReturn(Optional.of(u));

        // Act + Assert
        ApiException error = assertThrows(ApiException.class,
                () -> servicio.yo(new UsuarioAutenticado(4, "cliente@maestros.cl", "cliente")));
        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
    }

    @Test
    @DisplayName("Cambiar la contrasena exige la actual: si no coincide responde 400")
    void cambioDeContrasenaConActualIncorrecta() {
        // Arrange
        Usuario u = Datos.usuario(4, "cliente@maestros.cl", "cliente", encoder.encode("Clave.Segura1"));
        when(usuarios.findById(4)).thenReturn(Optional.of(u));
        UsuarioAutenticado actor = new UsuarioAutenticado(4, "cliente@maestros.cl", "cliente");

        // Act
        ApiException error = assertThrows(ApiException.class,
                () -> servicio.cambiarPassword(actor, new CambioPasswordRequest("No.Es.La1", "Nueva.Clave2")));

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(usuarios, never()).save(any());
    }
}
