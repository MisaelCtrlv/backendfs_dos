package cl.maestros.catalogo.dto.reporte;

import java.time.LocalDate;
import java.util.List;

// Resumen de un periodo. totalVendido y pedidosVigentes no cuentan los pedidos anulados.
public record ReporteVentasResponse(
        LocalDate desde,
        LocalDate hasta,
        int cantidadPedidos,
        int pedidosVigentes,
        long totalVendido,
        long ticketPromedio,
        long totalCuentaCorriente,
        List<VentaPorEstado> porEstado) {

    public record VentaPorEstado(String estado, int cantidad, long total) {
    }
}
