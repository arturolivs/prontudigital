package com.prontudigital.backend.agendamento.utils;

import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Subtracao de intervalos dentro de um dia: o que sobra do expediente depois de
 * descontar as indisponibilidades.
 *
 * <p>Usado pelo relatorio de ocupacao (RF20) para medir a capacidade real da
 * agenda: as horas de expediente do periodo menos as indisponibilidades
 * pontuais (ferias, folga, urgencia) que caem dentro dele. Sem o desconto,
 * duas semanas de ferias contavam como horas disponiveis e derrubavam a taxa
 * de ocupacao.
 *
 * <p>Nasceu para reconciliar o expediente com o antigo bloqueio recorrente
 * semanal, que descrevia a mesma semana-padrao pelo lado oposto. A V28
 * converteu aquelas regras em janelas de expediente com esta mesma conta.
 */
public final class ExpedienteEfetivo {

    private ExpedienteEfetivo() {
    }

    /**
     * Intervalo de horas dentro de um dia, meio-aberto: {@code [inicio, fim)}.
     *
     * <p>Meio-aberto porque um bloqueio que termina 12:00 nao colide com um
     * expediente que comeca 12:00 — e a mesma convencao que
     * {@code AgendamentoServiceImpl} usa ao comparar o agendamento com os
     * bloqueios.
     */
    public record Janela(LocalTime inicio, LocalTime fim) {
    }

    /**
     * O que sobra do expediente depois de descontar os bloqueios.
     *
     * <p>Lista vazia significa dia sem nenhuma janela util — ou porque o
     * expediente ja era vazio, ou porque os bloqueios cobrem tudo.
     */
    public static List<Janela> subtrair(List<Janela> expediente, List<Janela> bloqueios) {
        List<Janela> restante = new ArrayList<>();
        for (Janela janela : expediente) {
            restante.addAll(subtrairDeUma(janela, bloqueios));
        }
        return restante;
    }

    /** Verdadeiro quando os bloqueios nao deixam nenhum minuto util no expediente. */
    public static boolean cobreTudo(List<Janela> expediente, List<Janela> bloqueios) {
        return subtrair(expediente, bloqueios).isEmpty();
    }

    /** Soma das duracoes, em minutos. */
    public static long minutos(List<Janela> janelas) {
        long total = 0;
        for (Janela janela : janelas) {
            total += Duration.between(janela.inicio(), janela.fim()).toMinutes();
        }
        return total;
    }

    /**
     * Recorta uma janela com cada bloqueio, um de cada vez.
     *
     * <p>Um bloqueio no meio parte a janela em duas, por isso o resultado
     * parcial e realimentado a cada iteracao em vez de comparar o bloqueio
     * sempre com a janela original.
     */
    private static List<Janela> subtrairDeUma(Janela janela, List<Janela> bloqueios) {
        List<Janela> restante = new ArrayList<>();
        restante.add(janela);

        for (Janela bloqueio : bloqueios) {
            List<Janela> proximo = new ArrayList<>();
            for (Janela atual : restante) {
                boolean intersecta = bloqueio.inicio().isBefore(atual.fim())
                        && atual.inicio().isBefore(bloqueio.fim());
                if (!intersecta) {
                    proximo.add(atual);
                    continue;
                }
                // As bordas so viram janela quando sobra intervalo de fato:
                // comparar com isBefore descarta os pedacos de duracao zero.
                if (atual.inicio().isBefore(bloqueio.inicio())) {
                    proximo.add(new Janela(atual.inicio(), bloqueio.inicio()));
                }
                if (bloqueio.fim().isBefore(atual.fim())) {
                    proximo.add(new Janela(bloqueio.fim(), atual.fim()));
                }
            }
            restante = proximo;
        }

        return restante;
    }
}
