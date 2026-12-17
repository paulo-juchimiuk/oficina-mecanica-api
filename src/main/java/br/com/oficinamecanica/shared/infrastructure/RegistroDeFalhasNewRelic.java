package br.com.oficinamecanica.shared.infrastructure;

import br.com.oficinamecanica.shared.application.RegistroDeFalhas;
import com.newrelic.api.agent.NewRelic;
import org.springframework.stereotype.Component;

@Component
class RegistroDeFalhasNewRelic implements RegistroDeFalhas {

    @Override
    public void registrar(Throwable falha) {
        NewRelic.noticeError(falha);
    }
}
