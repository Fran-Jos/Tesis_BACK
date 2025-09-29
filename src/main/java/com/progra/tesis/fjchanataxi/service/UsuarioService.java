package com.progra.tesis.fjchanataxi.service;

import com.progra.tesis.fjchanataxi.dto.UsuarioDTO;

import com.progra.tesis.fjchanataxi.enums.EstadoUsuario;
import com.progra.tesis.fjchanataxi.enums.Rol;

import java.util.List;

public interface UsuarioService {

    UsuarioDTO crear(UsuarioDTO dto);                    // Crea un usuario
    UsuarioDTO actualizar(Long id, UsuarioDTO dto);      // Actualiza parcialmente
    void eliminar(Long id);                                       // Elimina por id
    UsuarioDTO obtener(Long id);                         // Detalle por id
    List<UsuarioDTO> listar();                           // Listado general

    // Búsquedas
    UsuarioDTO buscarPorCedula(String cedula);           // Exacta
    UsuarioDTO buscarPorEmail(String email);             // Exacta
    List<UsuarioDTO> buscarPorNombre(String nombre);     // Like
    List<UsuarioDTO> buscarPorApellido(String apellido); // Like
    List<UsuarioDTO> buscarPorNombreYApellido(String nombre, String apellido); // Like ambos
    List<UsuarioDTO> buscarPorRol(Rol rol);              // Por rol
    List<UsuarioDTO> buscarPorEstado(EstadoUsuario estado); // Por estado
    List<UsuarioDTO> buscarTextoLibre(String q);         // nombre, apellido, email, cédula (like)
}
