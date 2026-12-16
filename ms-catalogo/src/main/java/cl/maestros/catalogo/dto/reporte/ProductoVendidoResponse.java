package cl.maestros.catalogo.dto.reporte;

public record ProductoVendidoResponse(String codigo, String nombre, String categoria, long unidades, long total) {
}
