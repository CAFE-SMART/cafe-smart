package com.cafesmart.app.viewmodel.auth

import com.cafesmart.app.ui.auth.contrasenaValida

// ============================================================
// 17. VALIDACIONES DE LOS FORMULARIOS
// ============================================================

/**
 * AuthValidation contiene las reglas utilizadas
 * para comprobar los datos ingresados.
 *
 * Se utiliza desde AuthViewModel.
 *
 * Todas las funciones devuelven un mapa de errores.
 *
 * Si el mapa está vacío, no se detectaron
 * errores según las reglas correspondientes.
 */
object AuthValidation {


    // ========================================================
    // 18. EXPRESIONES REGULARES
    // ========================================================

    /**
     * Comprueba el formato básico de un correo.
     *
     * No verifica que el correo exista.
     */
    private val emailRegex =
        Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    /**
     * Comprueba que el celular:
     *
     * - Empiece por 3.
     * - Contenga exactamente 10 dígitos.
     */
    internal val phoneRegex =
        Regex("^3[0-9]{9}$")


    // ========================================================
    // 19. VALIDACIÓN DEL INICIO DE SESIÓN
    // ========================================================

    /**
     * Valida el correo y la contraseña de Login.
     *
     * Devuelve un mapa con los errores encontrados.
     */
    fun login(
        email: String,
        password: String
    ): Map<String, String> = buildMap {

        // Valida el formato del correo
        if (!emailRegex.matches(email.trim())) {

            put(
                "loginEmail",
                "Ingresa un correo electrónico válido."
            )
        }

        // Comprueba que la contraseña no esté vacía
        if (password.isBlank()) {

            put(
                "loginPassword",
                "Escribe tu contraseña."
            )
        }
    }


    // ========================================================
    // 20. VALIDACIÓN DEL REGISTRO - PASO 1
    // ========================================================

    /**
     * Comprueba el nombre y el modelo de negocio.
     *
     * El nombre es obligatorio y debe tener
     * máximo 30 caracteres después de trim().
     *
     * También es obligatorio seleccionar
     * un tipo de negocio.
     */
    fun stepOne(
        name: String,
        type: BusinessType?
    ): Map<String, String> = buildMap {

        // Comprueba que el nombre no esté vacío
        if (name.isBlank()) {

            put(
                "businessName",
                "Escribe el nombre del negocio."
            )

        } else if (name.trim().length > 30) {

            // Evita nombres superiores a 30 caracteres
            put(
                "businessName",
                "Máximo 30 caracteres."
            )
        }

        // Comprueba que se haya elegido el tipo de negocio
        if (type == null) {

            put(
                "businessType",
                "Selecciona el tipo de negocio."
            )
        }
    }


    // ========================================================
    // 21. VALIDACIÓN DEL REGISTRO - PASO 2
    // ========================================================

    /**
     * Valida los datos del administrador.
     *
     * Revisa:
     *
     * - Nombre.
     * - Apellidos.
     * - Teléfono.
     * - Correo electrónico.
     * - Contraseña.
     * - Confirmación de contraseña.
     */
    fun stepTwo(
        state: AuthUiState
    ): Map<String, String> = buildMap {


        // ----------------------------------------------------
        // VALIDAR NOMBRE
        // ----------------------------------------------------

        // Comprueba que el nombre no esté vacío
        if (state.firstName.isBlank()) {

            put(
                "firstName",
                "Ingresa tu nombre."
            )
        }


        // ----------------------------------------------------
        // VALIDAR APELLIDOS
        // ----------------------------------------------------

        // Comprueba que se hayan ingresado los apellidos
        if (state.lastName.isBlank()) {

            put(
                "lastName",
                "Ingresa tus apellidos."
            )
        }


        // ----------------------------------------------------
        // VALIDAR TELÉFONO
        // ----------------------------------------------------

        // Comprueba que sea un celular colombiano
        // de 10 dígitos que comience por 3
        if (!phoneRegex.matches(state.phone.trim())) {

            put(
                "phone",
                "Ingresa un celular de 10 dígitos " +
                        "que empiece por 3."
            )
        }


        // ----------------------------------------------------
        // VALIDAR CORREO ELECTRÓNICO
        // ----------------------------------------------------

        // Comprueba que tenga un formato de correo válido
        if (!emailRegex.matches(state.email.trim())) {

            put(
                "email",
                "Ingresa un correo válido."
            )
        }


        // ----------------------------------------------------
        // VALIDAR CONTRASEÑA
        // ----------------------------------------------------

        // Obtiene la contraseña escrita por el usuario
        val password = state.password

        /**
         * La contraseña debe cumplir:
         *
         * - Mínimo 8 caracteres.
         * - Al menos una letra mayúscula.
         * - Al menos una letra minúscula.
         * - Al menos un número.
         */
        // Es la misma regla del aviso en vivo de la pantalla (requisitosContrasena): una sola versión.
        if (!contrasenaValida(password)) {

            put(
                "password",
                "Mínimo 8 caracteres con mayúscula, " +
                        "minúscula y número."
            )
        }


        // ----------------------------------------------------
        // VALIDAR CONFIRMACIÓN DE CONTRASEÑA
        // ----------------------------------------------------

        /**
         * Comprueba que:
         *
         * - La confirmación no esté vacía.
         * - La confirmación sea igual a la contraseña.
         */
        if (
            state.passwordConfirmation != password ||
            state.passwordConfirmation.isBlank()
        ) {

            put(
                "passwordConfirmation",
                "Las contraseñas deben coincidir."
            )
        }
    }
}
