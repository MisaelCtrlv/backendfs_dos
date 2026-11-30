package cl.maestros.usuarios.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// Reglas de @Valid del registro: lo mismo que revisa el controlador antes de llegar al servicio (400)
class ValidacionesTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void crearValidador() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    @Test
    @DisplayName("Un registro con datos correctos no tiene errores")
    void registroValido() {
        var datos = new RegistroRequest("Ana", "Perez", "ana@correo.cl", "Clave.Segura1", "");
        assertTrue(validador.validate(datos).isEmpty());
    }

    @ParameterizedTest(name = "rechaza la contrasena \"{0}\"")
    @ValueSource(strings = {"corta1!", "sinmayuscula1!", "SINMINUSCULA1!", "SinNumero!!", "SinSimbolo123"})
    @DisplayName("Rechaza contrasenas debiles")
    void rechazaContrasenasDebiles(String clave) {
        var datos = new RegistroRequest("Ana", "Perez", "ana@correo.cl", clave, "");

        Set<ConstraintViolation<RegistroRequest>> errores = validador.validate(datos);

        assertEquals(1, errores.size());
        assertEquals("password", errores.iterator().next().getPropertyPath().toString());
    }

    @Test
    @DisplayName("Rechaza un correo con formato invalido")
    void rechazaCorreoInvalido() {
        var datos = new RegistroRequest("Ana", "Perez", "esto-no-es-correo", "Clave.Segura1", "");

        Set<ConstraintViolation<RegistroRequest>> errores = validador.validate(datos);

        assertEquals("correo", errores.iterator().next().getPropertyPath().toString());
    }
}
