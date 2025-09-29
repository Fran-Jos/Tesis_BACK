package com.progra.tesis.fjchanataxi.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegistroKilometrajeDTO {
    private Long id;
    private Long vehiculoId;         // FK
    private Long usuarioId;          // opcional: puede venir del token
    private LocalDateTime fecha;
    private Long odometro;
}
