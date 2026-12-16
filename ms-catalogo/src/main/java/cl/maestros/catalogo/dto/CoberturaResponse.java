package cl.maestros.catalogo.dto;

// Resultado de revisar si un punto esta dentro de la zona de despacho
public record CoberturaResponse(boolean dentro, double distanciaKm, double radioKm, double latitudLocal, double longitudLocal) {
}
