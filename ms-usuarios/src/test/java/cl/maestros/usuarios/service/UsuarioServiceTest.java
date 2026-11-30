package cl.maestros.usuarios.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cl.maestros.usuarios.Datos;
import cl.maestros.usuarios.dto.UsuarioActualizarRequest;
import cl.maestros.usuarios.dto.UsuarioCrearRequest;
import cl.maestros.usuarios.exception.ApiException;
import cl.maestros.usuarios.model.Usuario;
import cl.maestros.usuarios.repository.RolRepository;
import cl.maestros.usuarios.repository.UsuarioRepository;
import cl.maestros.usuarios.security.UsuarioAutenticado;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

// Reglas de permisos del CRUD de usuarios
@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final UsuarioAutenticado ADMIN = new UsuarioAutenticado(1, "admin@maestros.cl", "admin");
    private static final UsuarioAutenticado CLIENTE = new UsuarioAutenticado(4, "cliente@maestros.cl", "cliente");

    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private RolRepository roles;

    private UsuarioService servicio;

    @BeforeEach
    void preparar() {
        servicio = new UsuarioService(usuarios, roles, new BCryptPasswordEncoder(4));
    }

    @Test
    @DisplayName("Un cliente no puede ver la cuenta de otra persona (403)")
    void clienteNoVeCuentaAjena() {
        // Act
        ApiException error = assertThrows(ApiException.class, () -> servicio.obtener(2, CLIENTE));

        // Assert
        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verifyNoInteractions(usuarios);
    }

    @Test
    @DisplayName("Un cliente no puede cambiarse el rol a si mismo (403)")
    void clienteNoCambiaSuRol() {
        // Arrange
        Usuario u = Datos.usuario(4, "cliente@maestros.cl", "cliente", "hash");
        when(usuarios.findById(4)).thenReturn(Optional.of(u));
        var cambio = new UsuarioActualizarRequest("Camila", "Soto Reyes", "", "admin", null);

        // Act
        ApiException error = assertThrows(ApiException.class, () -> servicio.actualizar(4, cambio, CLIENTE));

        // Assert
        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("El administrador no puede desactivar su propia cuenta (409)")
    void adminNoSeDesactivaASiMismo() {
        // Act
        ApiException error = assertThrows(ApiException.class, () -> servicio.desactivar(1, ADMIN));

        // Assert
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
    }

    @Test
    @DisplayName("Desactivar no borra la fila: deja la cuenta inactiva para conservar sus pedidos")
    void desactivarDejaLaCuentaInactiva() {
        // Arrange
        Usuario u = Datos.usuario(4, "cliente@maestros.cl", "cliente", "hash");
        when(usuarios.findById(4)).thenReturn(Optional.of(u));

        // Act
        servicio.desactivar(4, ADMIN);

        // Assert
        assertFalse(u.isActivo());
        verify(usuarios).save(u);
        verify(usuarios, never()).delete(any());
    }

    @Test
    @DisplayName("Crear un usuario con un rol que no existe responde 400")
    void crearConRolInexistente() {
        // Arrange
        var datos = new UsuarioCrearRequest("Ana", "Perez", "ana@correo.cl", "Clave.Segura1", "", "gerente");
        when(usuarios.existsByCorreo("ana@correo.cl")).thenReturn(false);
        when(roles.findByNombre("gerente")).thenReturn(Optional.empty());

        // Act
        ApiException error = assertThrows(ApiException.class, () -> servicio.crear(datos));

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(usuarios, never()).save(any());
    }
}
