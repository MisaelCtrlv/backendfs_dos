package cl.maestros.catalogo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Crear o renombrar una categoria (el id lo asigna el servidor)
public record CategoriaRequest(
        @NotBlank(message = "El nombre de la categoria es obligatorio.")
        @Size(min = 3, max = 50, message = "El nombre de la categoria debe tener entre 3 y 50 caracteres.")
        String nombre) {
}
