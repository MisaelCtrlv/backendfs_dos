package cl.maestros.catalogo.dto.reporte;

import java.time.OffsetDateTime;

// Compras de un cliente en el periodo (sin pedidos anulados)
public record CompraClienteResponse(
        Integer idUsuario,
        String nombre,
        String correo,
        int cantidadPedidos,
        long totalComprado,
        OffsetDateTime ultimaCompra) {
}
