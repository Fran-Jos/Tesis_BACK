package com.progra.tesis.fjchanataxi.service;

import com.progra.tesis.fjchanataxi.dto.RegistroKilometrajeDTO;

import com.progra.tesis.fjchanataxi.enums.ClasificacionAlerta;
import com.progra.tesis.fjchanataxi.enums.EstadoAlerta;
import com.progra.tesis.fjchanataxi.enums.TipoAlerta;
import com.progra.tesis.fjchanataxi.model.*;
import com.progra.tesis.fjchanataxi.repository.*;
import com.progra.tesis.fjchanataxi.service.exception.RecursoNoEncontradoException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Lógica de negocio para Registro de Kilometraje. */
@Service @RequiredArgsConstructor
public class RegistroKilometrajeServiceImpl implements RegistroKilometrajeService {

    private static final int UMBRAL_PROXIMA_KM = 1500;

    private final RegistroKilometrajeRepository regRepo;
    private final VehiculoRepository vehiculoRepo;
    private final UsuarioRepository usuarioRepo;
    private final PlanMantenimientoRepository planRepo;
    private final AlertaRepository alertaRepo;

    /** Inserta un registro de km, actualiza km del vehículo y genera/actualiza alertas por KM. */
    @Override
    public RegistroKilometrajeDTO crear(RegistroKilometrajeDTO dto) {
        Vehiculo vehiculo = vehiculoRepo.findById(dto.getVehiculoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Vehículo no existe"));
        Usuario usuario = (dto.getUsuarioId() != null)
                ? usuarioRepo.findById(dto.getUsuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no existe"))
                : null;

        RegistroKilometraje reg = new RegistroKilometraje();
        reg.setVehiculo(vehiculo);
        reg.setUsuario(usuario);
        reg.setFecha(dto.getFecha());
        reg.setOdometro(dto.getOdometro());
        reg = regRepo.save(reg);

        // Actualiza odómetro del vehículo si aumenta
        if (vehiculo.getKmActual() == null || dto.getOdometro() > vehiculo.getKmActual()) {
            vehiculo.setKmActual(dto.getOdometro());
            vehiculoRepo.save(vehiculo);
        }

        // Reglas de alertas por KM
        List<PlanMantenimiento> planes = planRepo.findByVehiculoIdAndActivoTrue(vehiculo.getId());
        for (PlanMantenimiento plan : planes) {
            if (plan.getProximoKm() == null) continue;
            int faltan = plan.getProximoKm() - dto.getOdometro().intValue();
            if (faltan <= 0) {
                upsertAlertaKm(vehiculo, plan, ClasificacionAlerta.VENCIDA);
            } else if (faltan <= UMBRAL_PROXIMA_KM) {
                upsertAlertaKm(vehiculo, plan, ClasificacionAlerta.PROXIMA);
            }
        }

        return toDTO(reg);
    }

    /** Lista registros de un vehículo (desc por fecha). */
    @Override
    public List<RegistroKilometrajeDTO> listarPorVehiculo(Long vehiculoId) {
        return regRepo.findByVehiculoIdOrderByFechaDesc(vehiculoId).stream().map(this::toDTO).toList();
    }

    /** Lista registros hechos por un usuario (desc por fecha). */
    @Override
    public List<RegistroKilometrajeDTO> listarPorUsuario(Long usuarioId) {
        return regRepo.findByUsuarioIdOrderByFechaDesc(usuarioId).stream().map(this::toDTO).toList();
    }

    /** Lista registros por rango de fechas. */
    @Override
    public List<RegistroKilometrajeDTO> listarPorRangoFecha(Long vehiculoId, LocalDateTime desde, LocalDateTime hasta) {
        return regRepo.findByVehiculoIdAndFechaBetweenOrderByFechaDesc(vehiculoId, desde, hasta)
                .stream().map(this::toDTO).toList();
    }

    /** Retorna el último registro de un vehículo. */
    @Override
    public RegistroKilometrajeDTO ultimoDeVehiculo(Long vehiculoId) {
        return regRepo.findFirstByVehiculoIdOrderByFechaDesc(vehiculoId)
                .map(this::toDTO)
                .orElseThrow(() -> new RecursoNoEncontradoException("El vehículo no tiene registros de km"));
    }

    // ---- helpers de alertas ----
    private void upsertAlertaKm(Vehiculo vehiculo, PlanMantenimiento plan, ClasificacionAlerta clasif) {
        var existentes = alertaRepo.findByVehiculoIdAndPlanIdAndTipoAndClasificacionAndEstado(
                vehiculo.getId(), plan.getId(), TipoAlerta.KILOMETRAJE, clasif, EstadoAlerta.PENDIENTE);
        if (!existentes.isEmpty()) return;

        if (clasif == ClasificacionAlerta.VENCIDA) {
            alertaRepo.findFirstByVehiculoIdAndPlanIdAndTipoAndEstadoOrderByFechaProgramadaDesc(
                    vehiculo.getId(), plan.getId(), TipoAlerta.KILOMETRAJE, EstadoAlerta.PENDIENTE
            ).ifPresent(a -> {
                a.setClasificacion(ClasificacionAlerta.VENCIDA);
                a.setMensaje("Plan " + plan.getNombre() + " vencido por kilometraje");
                a.setFechaProgramada(LocalDate.now());
                alertaRepo.save(a);
            });
            return;
        }

        AlertaServiceImpl a = AlertaServiceImpl.builder()
                .vehiculo(vehiculo)
                .plan(plan)
                .tipo(TipoAlerta.KILOMETRAJE)
                .clasificacion(ClasificacionAlerta.PROXIMA)
                .mensaje("Plan " + plan.getNombre() + " próximo por kilometraje")
                .fechaProgramada(LocalDate.now())
                .estado(EstadoAlerta.PENDIENTE)
                .build();
        alertaRepo.save(a);
    }

    // ---- mapper ----
    private RegistroKilometrajeDTO toDTO(RegistroKilometraje e) {
        return RegistroKilometrajeDTO.builder()
                .id(e.getId())
                .vehiculoId(e.getVehiculo().getId())
                .vehiculoPlaca(e.getVehiculo().getPlaca())
                .usuarioId(e.getUsuario() != null ? e.getUsuario().getId() : null)
                .usuarioNombre(e.getUsuario() != null ? e.getUsuario().getNombre() + " " + e.getUsuario().getApellido() : null)
                .fecha(e.getFecha())
                .odometro(e.getOdometro())
                .build();
    }
}
