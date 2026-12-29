package com.prontudigital.backend.agendamento.entidades;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Janela semanal de atendimento do profissional (RF05).
 *
 * <p>E a unica regra semanal da agenda: o dia pode ter varias janelas, e o
 * intervalo entre elas (almoco, por exemplo) e simplesmente tempo sem
 * atendimento. As excecoes com data — ferias, folga num dia, urgencia — ficam
 * em {@link BloqueioHorario}. Um agendamento precisa caber inteiro em uma
 * destas janelas.
 *
 * <p>Ate a V28 havia tambem o bloqueio recorrente por dia da semana, que
 * descrevia a mesma semana-padrao pelo lado oposto; a migracao o converteu
 * em janelas daqui e removeu a tabela.
 */
@Entity
@Table(name = "horarios_trabalho")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HorarioTrabalho {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Gerado pelo banco (DEFAULT gen_random_uuid()): relido apos o INSERT,
    // senao a entidade recem-salva fica com uuid nulo ate a proxima consulta.
    @Generated(event = EventType.INSERT)
    @Column(name = "uuid", unique = true, insertable = false, updatable = false)
    private UUID uuid;

    @Column(name = "profissional_uuid", nullable = false)
    private UUID profissionalUuid;

    /** ISO-8601: 1=Segunda … 6=Sábado, 7=Domingo */
    @Column(name = "dia_semana", nullable = false)
    private Integer diaSemana;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fim", nullable = false)
    private LocalTime horaFim;

    @Column(name = "ativo", nullable = false)
    @Builder.Default
    private Boolean ativo = true;

    @CreationTimestamp
    @Column(name = "criado_em", updatable = false)
    private LocalDateTime criadoEm;

    /** Verdadeiro quando o intervalo cabe inteiro nesta janela. */
    public boolean contem(LocalTime inicio, LocalTime fim) {
        return !inicio.isBefore(horaInicio) && !fim.isAfter(horaFim);
    }
}
