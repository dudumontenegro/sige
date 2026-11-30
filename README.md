# SIGE — Sistema Integrado de Gestão de Encomendas

**Backend Avançado | Etapa 2 — Modelagem de domínio e arquitetura**

Equipe: Luis Eduardo Montenegro, Sergio Henrique, Leonardo Teixeira, Eduardo Cabral e Luca Magalhães.

## Problema e propósito

Centralizar pedidos personalizados, especificações, alterações, prazos, etapas de produção, pagamentos e conferência de materiais. O sistema reduz a dispersão de informações entre atendimento, produção, administração e entregas. Não integra redes sociais nem controla estoque físico ou contabilidade nesta fase.

## Arquitetura: monólito em camadas com domínio encapsulado

Um único processo Spring Boot e um banco PostgreSQL são suficientes para a operação de oito colaboradores. A separação em camadas facilita a divisão do trabalho entre cinco alunos, a manutenção e os testes, sem os custos de infraestrutura e coordenação de microsserviços. O domínio contém as regras de negócio e não depende dos repositórios; usa anotações JPA para persistência. Repositórios Spring Data separam o acesso aos dados. Em etapas futuras, services coordenarão transações e casos de uso, e controllers receberão requisições. Não é uma implementação de Clean Architecture nem uma arquitetura distribuída.

```text
sige/
├── docker/compose.yaml
├── docs/
│   ├── diagrama-classes.png
│   ├── diagrama-classes.svg
│   ├── diagrama-classes.puml
│   └── diagrama-classes.dot
├── src/
│   ├── main/
│   │   ├── java/br/edu/uniesp/sige/
│   │   │   ├── SigeApplication.java
│   │   │   ├── model/           # entidades, enums, regras
│   │   │   └── repository/      # raízes persistidas
│   │   └── resources/application.properties
│   └── test/                    # regras de domínio e integração JPA
├── .gitignore
├── .gitattributes
├── pom.xml
└── README.md
```

Referência estrutural: https://github.com/JonasBernardino/assistencia-uniesp. Foi possível confirmar a raiz e o POM da referência, mas não a árvore interna. A organização interna é uma adaptação convencional, não uma reprodução exata. Java 21 e Maven foram mantidos; adotou-se Spring Boot 3.5.0 como versão explícita e JPA com Jakarta. O Maven Wrapper não foi incorporado; o ambiente exige Maven instalado.

### Migrations (Flyway)

O esquema do banco é versionado com Flyway em `src/main/resources/db/migration` (`V1__esquema_inicial.sql`, `V2__indices_consulta_pedidos.sql`). O Hibernate roda com `ddl-auto=validate`: apenas confere se as entidades batem com o banco. Bancos que já tinham as tabelas criadas pelo Hibernate recebem baseline em V1 (`baseline-on-migrate`), sem perda de dados. Para mudar o esquema, crie um novo arquivo `V<n>__descricao.sql`; nunca edite um script já aplicado. Os testes usam H2 com esquema gerado pelo Hibernate e Flyway desligado.

## Modelo de domínio

| Entidade | Responsabilidade |
|---|---|
| Cliente | Identificação e contato |
| Colaborador | Identificação, perfil e situação ativa |
| Pedido | Raiz do agregado; estados, prazo, responsáveis, itens, pagamentos e conferência |
| ItemPedido | Produto, quantidade, personalização e preço unitário |
| AlteracaoPedido | Histórico de valores anteriores e novos, solicitação, avaliação e ciência |
| Pagamento | Recebimento parcial ou integral, forma, responsável e estorno |
| Material | Catálogo básico de insumos e unidade |
| NecessidadeMaterial | Quantidade necessária por pedido e disponibilidade conferida |

Relacionamentos: Pedido possui quatro coleções OneToMany com lado proprietário ManyToOne nas entidades filhas. Cliente e colaboradores podem participar de múltiplos pedidos; Material pode estar em diversas necessidades. A entidade associativa NecessidadeMaterial representa a relação entre Pedido e Material, porque contém quantidade e disponibilidade. Não há OneToOne ou ManyToMany diretos necessários. As listas são expostas como cópias imutáveis; alterações nas entidades filhas são feitas pelo agregado. O campo @Version e a revisão do pedido apoiam controle otimista de concorrência.

## Regras implementadas (hipóteses a validar)

- Pedido nasce como RASCUNHO, precisa de item para confirmar, passa por CONFIRMADO, EM_PRODUCAO, PRONTO e ENTREGUE; cancelamento é permitido antes da entrega e exige saldo recebido zerado.
- Alteração de item, quantidade, preço ou prazo é solicitada pelo atendimento, aprovada/rejeitada pela administração e exige ciência da produção. Aprovação invalida conferência de materiais e retorna à preparação. Uma alteração por vez evita conflitos.
- Produção exige conferência explícita de materiais (inclusive quando não há insumos adicionais); material indisponível impede conclusão da conferência.
- Pagamentos são valores positivos, em BigDecimal; não podem exceder o saldo. Estorno integral de um lançamento é permitido antes do encerramento. Entrega exige pedido pronto, quitação e ausência de alterações pendentes.
- Proprietário pode atuar nos perfis operacionais; checagem de perfil é uma regra básica do domínio, não autenticação. Autorização efetiva, transações, segurança e notificações serão tratadas em etapas futuras.
- O prazo é uma data de entrega consultável e permite identificar atrasos. A capacidade produtiva, previsão de conflitos e agenda visual serão tratadas em casos de uso futuros após levantamento de tempos reais. A confirmação não garante automaticamente disponibilidade produtiva.
- Catálogo de produtos separado não foi incluído: o item preserva o nome e as especificações específicas da encomenda. Estoque físico, reservas e compras estão fora do escopo. A conferência é manual.
- Cancelamento, estorno, liberação com saldo pendente, prazos e autoridade de aprovação são hipóteses da equipe, ainda não confirmadas pelo proprietário. Não há alteração independente de prazo sem um item associado nesta versão.

## UML

[Diagrama em SVG (vetorial)](docs/diagrama-classes.svg) | [PNG](docs/diagrama-classes.png) | [PlantUML editável](docs/diagrama-classes.puml). O diagrama apresenta atributos, tipos, métodos de domínio, multiplicidades e enums; getters e construtores são omitidos por legibilidade. O arquivo DOT permite regenerar a imagem com Graphviz.

## Executar localmente

Pré-requisitos: JDK 21, Maven 3.9+, Docker com Compose (ou PostgreSQL local).

```bash
# a partir da raiz do projeto
mvn test
docker compose -f docker/compose.yaml up -d
mvn spring-boot:run
```

O teste de integração utiliza H2 em memória; não necessita de Docker. A aplicação não expõe HTTP nesta etapa. A inicialização cria as tabelas no PostgreSQL; use Ctrl+C para parar a aplicação e `docker compose -f docker/compose.yaml down` para parar o banco (o volume permanece). As credenciais padrão são exclusivamente locais de desenvolvimento; configure DB_URL, DB_USER e DB_PASSWORD para outros ambientes.

## Testes e estado da entrega

Testes JUnit cobrem quitação, alteração com ciência, materiais e pagamento excedente. Um teste de integração verifica persistência do agregado. O ambiente de geração não dispõe de Maven nem acesso à rede para baixar dependências: a execução real de `mvn test` e a validação do Hibernate devem ser realizadas localmente antes de entregar. Nenhum resultado de teste Maven é declarado como aprovado.

## Publicação no GitHub

Crie um repositório vazio chamado `sige` na conta de um integrante. Na raiz extraída:

```bash
git init
git add .
git commit -m "feat: modelagem de dominio e arquitetura do SIGE"
git branch -M main
git remote add origin https://github.com/SEU-USUARIO/sige.git
git push -u origin main
```

Substitua SEU-USUARIO pelo usuário real. Em Settings > Collaborators, convide os quatro demais integrantes e confirme que aceitaram os convites. Se o repositório for privado, conceda também acesso ao professor. Entregue no Google Sala de Aula o link real do repositório, o PNG/SVG do UML e a justificativa registrada neste README.
# sige
