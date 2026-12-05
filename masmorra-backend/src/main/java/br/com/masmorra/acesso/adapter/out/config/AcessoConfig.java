package br.com.masmorra.acesso.adapter.out.config;

import br.com.masmorra.acesso.domain.model.Acesso.PoliticaAcesso;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class AcessoConfig {

    @Bean
    PoliticaAcesso politicaAcesso(@Value("${app.acesso.limite-tentativas:5}") int limite,
                                  @Value("${app.acesso.bloqueio-minutos:15}") int minutos) {
        return new PoliticaAcesso(limite, minutos);
    }
}
