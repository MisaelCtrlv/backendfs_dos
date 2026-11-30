package cl.maestros.usuarios.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cl.maestros.usuarios.Datos;
import cl.maestros.usuarios.model.Usuario;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// Pruebas del token: se generan y validan de verdad con jjwt (sin Spring ni base de datos)
class JwtServiceTest {

    private static final String CLAVE = "clave-de-prueba-solo-para-tests-0123456789";
    private static final String EMISOR = "ferreteria-ms-usuarios";
    private static final String API = "ferreteria-api";

    private final JwtService jwt = new JwtService(CLAVE, EMISOR, API, 120);

    @Test
    @DisplayName("El token generado se valida y trae el id, el correo y el rol del usuario")
    void generaYValida() {
        // Arrange
        Usuario u = Datos.usuario(7, "vendedor@maestros.cl", "vendedor", "hash");

        // Act
        UsuarioAutenticado leido = jwt.validar(jwt.generar(u));

        // Assert
        assertEquals(7, leido.id());
        assertEquals("vendedor@maestros.cl", leido.correo());
        assertEquals("vendedor", leido.rol());
        assertEquals(7200, jwt.segundosDeVigencia());
    }

    @Test
    @DisplayName("Si alguien cambia el rol dentro del token, la firma deja de calzar y se rechaza")
    void rechazaTokenAlterado() {
        // Arrange: contenido de un token de admin con la firma de un token de cliente
        String cliente = jwt.generar(Datos.usuario(4, "cliente@maestros.cl", "cliente", "hash"));
        String admin = jwt.generar(Datos.usuario(4, "cliente@maestros.cl", "admin", "hash"));
        String[] partesCliente = cliente.split("\\.");
        String[] partesAdmin = admin.split("\\.");
        String alterado = partesCliente[0] + "." + partesAdmin[1] + "." + partesCliente[2];

        // Act + Assert
        assertThrows(JwtException.class, () -> jwt.validar(alterado));
    }

    @Test
    @DisplayName("Un token vencido se rechaza")
    void rechazaTokenVencido() {
        // Arrange: un servicio que emite tokens que vencieron hace un minuto
        JwtService vencido = new JwtService(CLAVE, EMISOR, API, -1);
        String token = vencido.generar(Datos.usuario(4, "cliente@maestros.cl", "cliente", "hash"));

        // Act + Assert
        assertThrows(ExpiredJwtException.class, () -> jwt.validar(token));
    }

    @Test
    @DisplayName("Un token de otro emisor (aunque use la misma clave) se rechaza")
    void rechazaOtroEmisor() {
        // Arrange
        JwtService otro = new JwtService(CLAVE, "otro-sistema", API, 120);
        String token = otro.generar(Datos.usuario(4, "cliente@maestros.cl", "cliente", "hash"));

        // Act + Assert
        assertThrows(JwtException.class, () -> jwt.validar(token));
    }

    @Test
    @DisplayName("No arranca con una JWT_SECRET de menos de 32 caracteres")
    void exigeClaveLarga() {
        assertThrows(IllegalStateException.class, () -> new JwtService("corta", EMISOR, API, 120));
    }
}
