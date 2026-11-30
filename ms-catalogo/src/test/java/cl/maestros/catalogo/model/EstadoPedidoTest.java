package cl.maestros.catalogo.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// Reglas del modelo, sin Spring ni base de datos
class EstadoPedidoTest {

    @Test
    @DisplayName("Los estados avanzan en orden: Pendiente, En preparacion, Listo, Entregado")
    void avanzaEnOrden() {
        assertEquals(Optional.of(EstadoPedido.EN_PREPARACION), EstadoPedido.PENDIENTE.siguiente());
        assertEquals(Optional.of(EstadoPedido.LISTO), EstadoPedido.EN_PREPARACION.siguiente());
        assertEquals(Optional.of(EstadoPedido.ENTREGADO), EstadoPedido.LISTO.siguiente());
    }

    @Test
    @DisplayName("Entregado y Anulado son estados finales")
    void estadosFinales() {
        assertTrue(EstadoPedido.ENTREGADO.siguiente().isEmpty());
        assertTrue(EstadoPedido.ANULADO.siguiente().isEmpty());
    }

    @Test
    @DisplayName("Reconoce el texto del estado sin importar mayusculas ni espacios")
    void desdeTexto() {
        assertEquals(Optional.of(EstadoPedido.EN_PREPARACION), EstadoPedido.desdeTexto("  en preparación "));
        assertTrue(EstadoPedido.desdeTexto("Perdido").isEmpty());
    }

    @Test
    @DisplayName("El precio final es el de oferta si existe; si no, el de venta")
    void precioFinalDelProducto() {
        Producto p = new Producto();
        p.setPrecioVenta(6990);
        assertEquals(6990, p.precioFinal());

        p.setPrecioOferta(5990);
        assertEquals(5990, p.precioFinal());
    }
}
