package br.com.oficinamecanica.ordemservico.application;

import br.com.oficinamecanica.ordemservico.domain.OrdemServico;

public interface RegistroDeTelemetria {

    void registrarTransicao(OrdemServico ordemServico);
}
