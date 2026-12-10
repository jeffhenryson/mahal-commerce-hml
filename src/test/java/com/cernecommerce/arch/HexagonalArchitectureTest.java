package com.cernecommerce.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * Garante as fronteiras da arquitetura hexagonal:
 *  - core (domain + ports + services) nunca depende de adapter ou infra
 *  - core.service nunca importa classes de adapter
 *  - adapter.in nunca depende de adapter.out (e vice-versa)
 */
class HexagonalArchitectureTest {

    static JavaClasses classes;

    @BeforeAll
    static void loadClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.cernecommerce");
    }

    @Test
    void core_domain_must_not_depend_on_adapters_or_infra() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..core.domain..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..adapter..", "..infra..");

        rule.check(classes);
    }

    @Test
    void core_ports_must_not_depend_on_adapters_or_infra() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..core.ports..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..adapter..", "..infra..");

        rule.check(classes);
    }

    @Test
    void core_services_must_not_depend_on_adapters_or_infra() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..core.service..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..adapter..", "..infra..");

        rule.check(classes);
    }

    @Test
    void adapter_in_must_not_depend_on_adapter_out() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..adapter.in..")
                .should().dependOnClassesThat()
                .resideInAPackage("..adapter.out..");

        rule.check(classes);
    }

    @Test
    void adapter_out_must_not_depend_on_adapter_in() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..adapter.out..")
                .should().dependOnClassesThat()
                .resideInAPackage("..adapter.in..");

        rule.check(classes);
    }

    @Test
    void adapter_in_controllers_must_not_depend_on_output_ports() {
        // Impede que controllers acessem repositórios/ports de saída diretamente,
        // bypassing o use case. Adaptadores em adapter.in.sse podem implementar ports de saída.
        //
        // Duas exceções conscientes, e as duas são a MESMA exceção: preocupação de borda HTTP,
        // não regra de negócio. Nenhuma delas é brecha geral — o predicado nomeia dois pacotes,
        // e qualquer outro out port continua proibido.
        //
        // 1. core.ports.out.ratelimit (PLAT-C030). Rate limit é preocupação de borda HTTP — a
        // chave é IP ou usuário autenticado, "quantas requisições isso aguenta nesta janela" —
        // não regra de negócio. Forçar essa checagem a atravessar CrmUseCase/EstoqueUseCase/
        // ShopUseCase obrigaria cada assinatura a carregar um parâmetro só de infraestrutura
        // (identificador de rate limit) sem nenhum significado para o caso de uso em si.
        //
        // 2. core.ports.out.sse (PLAT-C051). O bilhete de stream é preocupação de AUTENTICAÇÃO de
        // borda: ele existe só porque a API EventSource do navegador não envia headers, e sem ele
        // GET /notifications/stream respondia 401 para todo cliente de navegador. Levar
        // issue(username, ttlSeconds) para um port de entrada colocaria TTL e token opaco dentro
        // de NotificationUseCase, que não sabe nem que HTTP existe — seria piorar a fronteira
        // para satisfazer a regra que a protege. O outro consumidor do port,
        // SseTicketAuthenticationFilter, já vive em infra.security pela mesma razão.
        //
        // Mesmo raciocínio de core_service_may_only_use_spring_transaction logo abaixo: exceções
        // estreitas e documentadas.
        DescribedPredicate<JavaClass> outputPortButNotEdgeConcern =
                JavaClass.Predicates.resideInAPackage("..core.ports.out..")
                        .and(not(JavaClass.Predicates.resideInAPackage("..core.ports.out.ratelimit..")))
                        .and(not(JavaClass.Predicates.resideInAPackage("..core.ports.out.sse..")));

        ArchRule rule = noClasses()
                .that().resideInAPackage("..adapter.in.controller..")
                .should().dependOnClassesThat(outputPortButNotEdgeConcern);

        rule.check(classes);
    }

    @Test
    void core_domain_and_ports_must_not_depend_on_spring() {
        // core/domain e core/ports não devem ter nenhuma dependência de Spring.
        noClasses()
                .that().resideInAnyPackage("..core.domain..", "..core.ports..")
                .should().dependOnClassesThat()
                .resideInAPackage("org.springframework..")
                .check(classes);
    }

    @Test
    void core_service_may_only_use_spring_transaction() {
        // Exceção consciente: @Transactional em core/service é aceito para manter
        // a demarcação transacional no nível do use-case, evitando transações
        // órfãs em operações multi-passo. Spring MVC, Data, Security e outros
        // módulos Spring continuam proibidos em core/.
        DescribedPredicate<JavaClass> springButNotTransaction =
                JavaClass.Predicates.resideInAPackage("org.springframework..")
                        .and(not(JavaClass.Predicates.resideInAPackage("org.springframework.transaction..")));

        noClasses()
                .that().resideInAPackage("..core.service..")
                .should().dependOnClassesThat(springButNotTransaction)
                .check(classes);
    }

    @Test
    void adapter_dtos_must_not_enter_core_service() {
        noClasses()
                .that().resideInAPackage("..core.service..")
                .should().dependOnClassesThat()
                .resideInAPackage("..adapter.in.dtos..")
                .check(classes);
    }

    @Test
    void adapter_must_not_access_core_service_directly() {
        noClasses()
                .that().resideInAPackage("..adapter..")
                .should().dependOnClassesThat()
                .resideInAPackage("..core.service..")
                .check(classes);
    }

    @Test
    void infra_notification_must_not_depend_on_adapter_in_dtos() {
        // Impede que listeners/serviços de infra importem DTOs de resposta HTTP —
        // a conversão domain→DTO deve ficar no adapter de entrada.
        noClasses()
                .that().resideInAPackage("..infra.notification..")
                .should().dependOnClassesThat()
                .resideInAPackage("..adapter.in.dtos..")
                .check(classes);
    }

    @Test
    void adapter_in_controllers_must_not_depend_on_infra_notification() {
        // Impede que controllers usem diretamente componentes de infra de notificação.
        // SseEmitterRegistry está em adapter.in.sse (implementação de output port) — correto.
        noClasses()
                .that().resideInAPackage("..adapter.in.controller..")
                .should().dependOnClassesThat()
                .resideInAPackage("..infra.notification..")
                .check(classes);
    }

    @Test
    void services_must_only_implement_use_case_ports() {
        ArchRule rule = classes()
                .that().resideInAPackage("..core.service..")
                .and().areNotInterfaces()
                .and().areNotAnonymousClasses()
                // Tipos aninhados (ex.: ProdutoTesteService.Calculo) são auxiliares do service, não services.
                .and().areTopLevelClasses()
                .should().implement(
                        com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage("..core.ports.in..")
                                .or(com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage("..core.ports.out.."))
                );

        rule.check(classes);
    }
}
