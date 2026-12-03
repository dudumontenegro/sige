# Prova: como explicar a API de Encomendas do SIGE

> Guia para **interpretar o código** da minha parte (a API de Pedidos/Encomendas) e **saber explicar** como ela funciona.
> Leia com o código aberto ao lado. Cada seção indica o arquivo correspondente.

---

## 0. Resumo em 1 minuto (para abrir a apresentação)

> "Minha parte foi a **API REST de encomendas**. O modelo de domínio que a equipe fez na Etapa 2 já tinha as regras de negócio dentro da entidade `Pedido`. Eu construí as camadas em volta dele: **controller** (rotas HTTP), **DTOs** (o que entra e o que sai), **service** (casos de uso com transação), **repository** com filtros dinâmicos, **tratamento centralizado de erros** e o **banco no Neon versionado com Flyway**. A API cobre o ciclo completo da encomenda: cadastrar, listar com filtros, adicionar e remover itens, calcular o total, confirmar, conferir materiais, produzir, pagar, entregar e cancelar. O princípio central é que **o service não decide nada: quem decide é o domínio**. O service só carrega, delega e salva."

---

## 1. Mapa dos arquivos

```
src/main/java/br/edu/uniesp/sige/
├── controller/PedidoController.java     ← porta de entrada HTTP
├── dto/
│   ├── PedidoRequest.java               ← JSON de cadastro
│   ├── ItemPedidoRequest.java           ← JSON de item
│   ├── PagamentoRequest.java            ← JSON de pagamento
│   ├── AcaoPedidoRequest.java           ← JSON de ações (quem está agindo)
│   ├── PedidoResponse.java              ← JSON de resposta
│   └── TotalResponse.java               ← JSON do total
├── service/PedidoService.java           ← casos de uso + transação
├── repository/PedidoRepository.java     ← acesso ao banco + filtros
├── exception/
│   ├── RecursoNaoEncontradoException.java
│   └── TratadorDeErros.java             ← exceção → resposta HTTP
├── config/DadosIniciais.java            ← dados de exemplo
└── model/Pedido.java                    ← (Etapa 2) regras; eu adicionei removerItem()

src/main/resources/
├── application.properties               ← NÃO versionado (tem credenciais)
├── application.properties.example       ← modelo sem senha
└── db/migration/
    ├── V1__esquema_inicial.sql
    └── V2__indices_consulta_pedidos.sql
```

**Camadas e quem conhece quem:**

```
Controller ──conhece──► Service ──conhece──► Repository
    │                      │
    └── DTOs ◄─────────────┘ (o service converte Entidade → DTO)
                           │
                           └──conhece──► Domínio (Pedido)
```

O domínio **não conhece** nenhuma das outras camadas. A dependência sempre aponta para dentro.

---

## 2. A viagem de uma requisição (o mais importante)

Se você entender esta seção, consegue explicar o projeto inteiro.

### Cenário: cadastrar uma encomenda

```http
POST /api/pedidos
Content-Type: application/json

{
  "clienteId": 1,
  "atendenteId": 1,
  "canal": "WHATSAPP",
  "prazoEntrega": "2026-12-20",
  "itens": [
    { "produto": "Caneca", "quantidade": 2, "especificacao": "Azul com nome", "valorUnitario": 25.00 }
  ]
}
```

**Passo 1: o Spring recebe e converte o JSON** (Jackson)
O texto JSON vira um objeto `PedidoRequest`. `"WHATSAPP"` vira o enum `Canal.WHATSAPP` e `"2026-12-20"` vira um `LocalDate`.
Se o JSON estiver quebrado ou o enum não existir → `HttpMessageNotReadableException` → **400**.

**Passo 2: Bean Validation (`@Valid`)**
```java
@PostMapping
public ResponseEntity<PedidoResponse> cadastrar(@RequestBody @Valid PedidoRequest req) {
```
O `@Valid` verifica as anotações do record:
```java
public record PedidoRequest(
        @NotNull Long clienteId,
        @NotNull Long atendenteId,
        @NotNull Canal canal,
        @NotNull @FutureOrPresent LocalDate prazoEntrega,   // não pode ser data passada
        List<@Valid ItemPedidoRequest> itens) {}           // valida CADA item da lista
```
Se algo falhar → `MethodArgumentNotValidException` → **400** com a lista dos campos inválidos.
**Até aqui o banco nem foi consultado.** Essa é a vantagem de validar na entrada.

**Passo 3: o controller chama o service**
```java
PedidoResponse criado = service.cadastrar(req);
return ResponseEntity.created(URI.create("/api/pedidos/" + criado.id())).body(criado);
```
O `ResponseEntity.created(...)` devolve **201 Created** com o header `Location: /api/pedidos/15`. Esse é o padrão REST: quando se cria um recurso, informa-se onde ele está.

**Passo 4: o service abre uma transação e orquestra**
```java
@Service
@Transactional                       // ← vale para todos os métodos da classe
public class PedidoService {

    public PedidoResponse cadastrar(PedidoRequest req) {
        Cliente cliente = clientes.findById(req.clienteId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente", req.clienteId()));   // 404
        Pedido pedido = new Pedido(cliente, colaborador(req.atendenteId()), req.canal(), req.prazoEntrega());
        if (req.itens() != null) {
            req.itens().forEach(i -> adicionar(pedido, i));
        }
        return PedidoResponse.de(pedidos.save(pedido));
    }
```
- Busca o cliente; se não existir → **404**.
- Busca o colaborador pelo helper `colaborador(id)`; se não existir → **404**.
- **Cria o `Pedido` pelo construtor do domínio.** O construtor verifica:
  - se o atendente está ativo e tem perfil `ATENDIMENTO` (ou `PROPRIETARIO`); se não → `IllegalStateException` → **422**;
  - se o prazo não está no passado; se estiver → `IllegalArgumentException` → **400**.
- Adiciona cada item com `pedido.adicionarItem(...)`, que **só funciona em RASCUNHO**.
- `pedidos.save(pedido)` grava o pedido e, por **cascade**, grava os itens junto.

**Passo 5: a resposta é montada dentro da transação**
`PedidoResponse.de(pedido)` lê cliente, atendente e itens, que são relações **LAZY** (carregadas sob demanda). Como `spring.jpa.open-in-view=false`, isso **só funciona dentro da transação**. Por isso o DTO é montado no service, e não no controller.

**Passo 6: o método termina e a transação faz commit**
Se qualquer exceção tiver acontecido no meio, o Spring faz **rollback** e nada é gravado. É o "tudo ou nada".

**Passo 7: o Jackson transforma o `PedidoResponse` em JSON**
```json
{
  "id": 15, "status": "RASCUNHO", "canal": "WHATSAPP",
  "cliente": { "id": 1, "nome": "Maria Souza" },
  "atendente": { "id": 1, "nome": "Ana (Atendimento)" },
  "produtor": null, "entregador": null,
  "criadoEm": "2026-12-02T22:30:00", "prazoEntrega": "2026-12-20",
  "atrasado": false, "entregueEm": null, "motivoCancelamento": null,
  "materiaisConferidos": false,
  "itens": [ { "id": 31, "produto": "Caneca", "quantidade": 2, "especificacao": "Azul com nome",
               "valorUnitario": 25.00, "subtotal": 50.00 } ],
  "total": 50.00, "totalPago": 0, "saldo": 50.00
}
```
As datas saem como texto ISO, e não como número, por causa de `spring.jackson.serialization.write-dates-as-timestamps=false`.

---

## 3. Leitura comentada de cada arquivo

### 3.1 `PedidoController.java`: rotas HTTP

**Responsabilidade:** traduzir HTTP em chamada Java. **Não tem lógica.**

| Anotação | O que faz |
|---|---|
| `@RestController` | Classe que responde HTTP; o retorno vira JSON automaticamente |
| `@RequestMapping("/api/pedidos")` | Prefixo de todas as rotas |
| `@PathVariable Long id` | Pega o `{id}` da URL |
| `@RequestParam(required = false)` | Pega `?status=...` da URL; se não vier, fica `null` |
| `@RequestBody @Valid` | Lê o corpo JSON e valida |
| `@ResponseStatus(HttpStatus.CREATED)` | Muda o status de sucesso para 201 |
| `@DateTimeFormat(iso = DATE)` | Aceita `?prazoDe=2026-12-01` |

**Injeção de dependência pelo construtor:**
```java
private final PedidoService service;
public PedidoController(PedidoService service) { this.service = service; }
```
O Spring cria o `PedidoService` e o entrega aqui. O campo é `final`, então não muda depois de criado. Isso é preferível a `@Autowired` no campo, porque deixa a dependência explícita e facilita os testes.

**Tabela de rotas:**

| Método | Rota | Corpo | Status de sucesso |
|---|---|---|---|
| POST | `/api/pedidos` | `PedidoRequest` | 201 |
| GET | `/api/pedidos` | (filtros na URL) | 200 |
| GET | `/api/pedidos/{id}` | — | 200 |
| GET | `/api/pedidos/{id}/total` | — | 200 |
| POST | `/api/pedidos/{id}/itens` | `ItemPedidoRequest` | 201 |
| DELETE | `/api/pedidos/{id}/itens/{itemId}` | — | 200 |
| POST | `/api/pedidos/{id}/confirmar` | — | 200 |
| POST | `/api/pedidos/{id}/conferencia-materiais` | `{colaboradorId}` | 200 |
| POST | `/api/pedidos/{id}/producao/iniciar` | `{colaboradorId}` | 200 |
| POST | `/api/pedidos/{id}/producao/finalizar` | `{colaboradorId}` | 200 |
| POST | `/api/pedidos/{id}/pagamentos` | `{colaboradorId, valor, forma}` | 201 |
| POST | `/api/pedidos/{id}/entregar` | `{colaboradorId}` | 200 |
| POST | `/api/pedidos/{id}/cancelar` | `{colaboradorId, motivo}` | 200 |

**Por que `POST /{id}/entregar` e não `PATCH /{id}` com `{"status":"ENTREGUE"}`?**
Cada mudança de status tem regras e dados diferentes: entregar exige pagamento, cancelar exige motivo. Um PATCH genérico permitiria pular etapas e concentraria todas as regras num único lugar cheio de `if`s. Com uma rota por ação, cada caso de uso fica **explícito** e **separado**.

---

### 3.2 DTOs: o contrato da API

**O que é DTO:** *Data Transfer Object*, um objeto que só carrega dados entre a API e quem a chama.

**Por que `record`:** é imutável, tem construtor, getters, `equals` e `toString` automáticos, e cabe em uma linha.

**Por que não devolver a entidade `Pedido` direto:**
1. **Relações LAZY**: o Jackson tentaria ler relações fora da transação e daria erro (`LazyInitializationException`).
2. **Loop infinito**: `Pedido` → `ItemPedido` → `Pedido` → ...
3. **Vazamento**: campos internos como `versao` e `revisao` apareceriam.
4. **Acoplamento**: mudar uma coluna no banco quebraria o JSON dos clientes da API.
5. **Campos calculados**: `total`, `saldo` e `atrasado` não são colunas; o DTO os calcula.

**Validações:**

| DTO | Campo | Regra |
|---|---|---|
| `PedidoRequest` | `prazoEntrega` | `@FutureOrPresent`: hoje ou depois |
| `PedidoRequest` | `itens` | opcional; cada item é validado com `@Valid` |
| `ItemPedidoRequest` | `produto`, `especificacao` | `@NotBlank`: não pode ser vazio nem só espaços |
| `ItemPedidoRequest` | `quantidade` | `@Positive`: maior que zero |
| `ItemPedidoRequest` | `valorUnitario` | `@DecimalMin("0.00")` + `@Digits(integer=12, fraction=2)`: no máximo 2 casas decimais |
| `PagamentoRequest` | `valor` | `@Positive` + `@Digits(12,2)` |
| `PagamentoRequest` | `forma` | enum `PIX`, `DINHEIRO`, `CARTAO`, `TRANSFERENCIA` |
| `AcaoPedidoRequest` | `colaboradorId` | `@NotNull`; `motivo` é opcional aqui (o domínio exige no cancelamento) |

**`PedidoResponse.de(Pedido p)`**, um *factory method* estático:
```java
p.estaAtrasado(LocalDate.now())   // regra do domínio: prazo < hoje e não encerrado
p.total()                          // soma dos subtotais
p.totalPago()                      // soma dos pagamentos NÃO estornados
p.saldo()                          // total - totalPago
```
Os records internos `Referencia(id, nome)` e `Item(...)` evitam devolver o objeto `Cliente` ou `Colaborador` inteiro: só o necessário.

---

### 3.3 `PedidoService.java`: casos de uso

**A frase-chave:** *"O service orquestra; o domínio decide."*

Todos os métodos de escrita seguem o **mesmo padrão de 3 passos**:
```java
public PedidoResponse entregar(Long id, AcaoPedidoRequest req) {
    Pedido pedido = pedido(id);                          // 1. CARREGAR   (404 se não existe)
    pedido.entregar(colaborador(req.colaboradorId()));   // 2. DELEGAR    (o domínio valida tudo)
    return salvar(pedido);                               // 3. SALVAR     (+ converter em DTO)
}
```

**Por que não colocar `if (pedido.getStatus() != PRONTO) throw ...` no service?**
A regra já existe em `Pedido.entregar()`. Repeti-la criaria **duas fontes de verdade**: se um dia a regra mudar em um lugar e não no outro, o sistema fica inconsistente. Além disso, os testes de domínio (`PedidoTest`) já garantem a regra sem precisar subir o Spring.

**Helpers privados:**
```java
private Pedido pedido(Long id) {
    return pedidos.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Pedido", id));
}
private Colaborador colaborador(Long id) { ... "Colaborador" ... }
private PedidoResponse salvar(Pedido pedido) {
    return PedidoResponse.de(pedidos.saveAndFlush(pedido));
}
```
- `findById` devolve um `Optional`, e o `orElseThrow` transforma "não achou" em 404.
- **`saveAndFlush` em vez de `save`**: o `flush` força o Hibernate a mandar o SQL **na hora**. Assim, um item recém-adicionado já volta com `id` na resposta. Também faz um conflito de versão (409) aparecer dentro do método, e não só no commit.

**`@Transactional`:**
- Na classe: todo método público roda numa transação. Se uma exceção acontecer, é feito **rollback**.
- `@Transactional(readOnly = true)` em `buscar`, `listar` e `calcularTotal`: indica que o método só lê. O Hibernate pula a verificação de mudanças (*dirty checking*), o que é mais rápido.

**`removerItem`:** o service procura o item **dentro da lista do pedido**:
```java
ItemPedido item = pedido.getItens().stream()
        .filter(i -> Objects.equals(i.getId(), itemId))
        .findFirst()
        .orElseThrow(() -> new RecursoNaoEncontradoException("Item", itemId));
pedido.removerItem(item);
```
Isso garante que não se remove um item de **outro** pedido. Se o `itemId` existe mas pertence a outro pedido, a resposta é 404.

**`listar`, que combina filtros:**
```java
Specification<Pedido> filtro = Specification.allOf(
        Filtros.status(status),
        Filtros.cliente(clienteId),
        Filtros.prazoDe(prazoDe),
        Filtros.prazoAte(prazoAte),
        Filtros.atrasado(atrasado, LocalDate.now()));
return pedidos.findAll(filtro, Sort.by("prazoEntrega", "id")).stream()
        .map(PedidoResponse::de).toList();
```
Os resultados vêm ordenados pelo prazo mais próximo primeiro e, em caso de empate, pelo id.

---

### 3.4 `PedidoRepository.java`: banco e filtros

```java
public interface PedidoRepository extends JpaRepository<Pedido, Long>, JpaSpecificationExecutor<Pedido> {
```
- **`JpaRepository<Pedido, Long>`**: é só uma interface, sem implementação. O Spring Data gera a classe em tempo de execução, e você ganha `findById`, `findAll`, `save`, `saveAndFlush`, `delete` e `count` de graça.
- **`JpaSpecificationExecutor`**: acrescenta `findAll(Specification)`, para consultas montadas dinamicamente.

**Specification, o truque do `null`:**
```java
public static Specification<Pedido> status(StatusPedido status) {
    return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
}
```
- `root` é a entidade `Pedido` na consulta (o "FROM pedidos").
- `cb` é o `CriteriaBuilder`, uma fábrica de condições (`equal`, `lessThan`, `and`, `not`...).
- **Devolver `null` significa "não filtre por isso"**, e o `allOf` ignora os nulos.

Resultado: `GET /api/pedidos?status=CONFIRMADO&clienteId=1` vira
`WHERE status = 'CONFIRMADO' AND cliente_id = 1`, sem escrever um método para cada combinação. Com 5 filtros, seriam 2⁵ = 32 combinações possíveis.

**Filtro `atrasado`:**
```java
var encerrado = root.get("status").in(EnumSet.of(ENTREGUE, CANCELADO));
var vencido   = cb.and(cb.lessThan(root.get("prazoEntrega"), hoje), cb.not(encerrado));
return atrasado ? vencido : cb.not(vencido);
```
É a **mesma regra** de `Pedido.estaAtrasado()`, só que traduzida para SQL, para o banco filtrar em vez de trazer tudo para a memória. `atrasado=false` devolve o oposto: pedidos em dia **ou** já encerrados.

**Por que só existe repositório de `Pedido`, e não de `ItemPedido` ou `Pagamento`?**
Porque `Pedido` é a **raiz do agregado**. Itens e pagamentos só existem dentro de um pedido e são salvos junto com ele (`cascade = CascadeType.ALL`). Um repositório de itens permitiria alterá-los **sem passar pelas regras do pedido**.

---

### 3.5 `TratadorDeErros.java`: exceções viram HTTP

```java
@RestControllerAdvice
public class TratadorDeErros {
```
**`@RestControllerAdvice`** intercepta exceções lançadas em **qualquer** controller. Isso centraliza o tratamento: não existe nenhum `try/catch` espalhado pelo código.

| Exceção | Quem lança | Status | Título |
|---|---|---|---|
| `MethodArgumentNotValidException` | `@Valid` no DTO | **400** | Requisição inválida (lista os campos) |
| `HttpMessageNotReadableException` | Jackson (JSON ruim, enum inválido, data errada) | **400** | Requisição mal formada |
| `MethodArgumentTypeMismatchException` | `?status=XYZ`, `/api/pedidos/abc` | **400** | Requisição mal formada |
| `IllegalArgumentException` | `Validacao.texto`, prazo inválido, quantidade ≤ 0 | **400** | Dado inválido |
| `ArithmeticException` | `setScale(2, UNNECESSARY)` com 3 casas decimais | **400** | Dado inválido |
| `RecursoNaoEncontradoException` | service (`orElseThrow`) | **404** | Recurso não encontrado |
| `OptimisticLockingFailureException` | Hibernate (`@Version`) | **409** | Conflito de concorrência |
| `IllegalStateException` | `Validacao.exigir` no domínio | **422** | Regra de negócio violada |
| qualquer outra | — | 500 | (padrão do Spring) |

**Formato da resposta, ProblemDetail (RFC 9457), nativo do Spring 6:**
```json
{
  "type": "about:blank",
  "title": "Regra de negócio violada",
  "status": 422,
  "detail": "Pedido não liberado para entrega",
  "instance": "/api/pedidos/15/entregar"
}
```

**400 versus 422, a diferença que mais vale explicar:**
- **400 Bad Request**: *"o que você mandou está errado"*. Quantidade 0, data no formato errado, campo faltando.
- **422 Unprocessable Entity**: *"o que você mandou está correto, mas o pedido não está num estado que permita isso"*. Entregar sem pagar, adicionar item em pedido confirmado, colaborador com perfil errado.

**Por que isso funciona sem `try/catch`?** Porque o domínio segue uma convenção:
```java
// model/Validacao.java
static void exigir(boolean ok, String mensagem) { if(!ok) throw new IllegalStateException(mensagem); }
```
Toda regra de negócio usa `Validacao.exigir(...)`, então toda violação vira `IllegalStateException`, que vira 422 automaticamente.

**Concorrência (409), passo a passo:**
1. A Ana e o Bruno abrem o pedido 15 ao mesmo tempo, ambos com `versao = 3`.
2. A Ana registra um pagamento. O Hibernate executa `UPDATE pedidos ... SET versao = 4 WHERE id = 15 AND versao = 3`, e 1 linha é alterada.
3. O Bruno tenta entregar. O Hibernate executa `UPDATE ... WHERE id = 15 AND versao = 3`, e **0 linhas** são alteradas, porque a versão já é 4.
4. O Hibernate lança `OptimisticLockingFailureException`, que vira **409**: "tente novamente".

Detalhe: o `@Version` só sobe quando a **linha do pedido** muda. Por isso o domínio tem `tocar()` (que faz `revisao++`) em toda operação: até adicionar um pagamento, que só mexe na tabela `pagamentos`, altera a linha do pedido e incrementa a versão.

---

### 3.6 `RecursoNaoEncontradoException.java`

```java
public class RecursoNaoEncontradoException extends RuntimeException {
    public RecursoNaoEncontradoException(String recurso, Long id) {
        super(recurso + " " + id + " não encontrado");   // "Pedido 99 não encontrado"
    }
}
```
**Por que `RuntimeException` (unchecked)?** Para não obrigar todo método a declarar `throws`. Além disso, o `@Transactional` faz rollback automático em exceções unchecked.

---

### 3.7 `DadosIniciais.java`: o seed

```java
@Component
@ConditionalOnProperty(name = "sige.seed", havingValue = "true", matchIfMissing = true)
class DadosIniciais implements CommandLineRunner {
```
- **`CommandLineRunner`**: o método `run()` executa **uma vez**, logo depois que a aplicação sobe.
- **`@ConditionalOnProperty`**: só cria esse componente se `sige.seed=true`. Nos testes está `false`.
- Só insere se a tabela estiver vazia (`count() == 0`), então não duplica a cada reinício.
- **Por que existe:** ainda não há rotas para cadastrar cliente e colaborador, e sem eles não dá para criar pedido.

| ID | Colaborador | Perfil |
|---|---|---|
| 1 | Ana | ATENDIMENTO |
| 2 | Bruno | PRODUCAO |
| 3 | Carla | ADMINISTRACAO |
| 4 | Diego | ENTREGA |
| 5 | Eva | PROPRIETARIO (pode tudo) |

---

### 3.8 Banco: Neon + Flyway + `application.properties`

**Neon:** PostgreSQL na nuvem (serverless). Ele **desliga o compute quando fica ocioso**, e por isso:
```properties
spring.datasource.hikari.maximum-pool-size=5        # poucas conexões: o plano grátis tem limite
spring.datasource.hikari.keepalive-time=120000      # "cutuca" a conexão a cada 2 min
spring.datasource.hikari.max-lifetime=600000        # recicla a conexão a cada 10 min
```
O Hikari é o pool de conexões: ele mantém conexões abertas e reaproveita, porque abrir uma conexão nova a cada requisição seria lento.

**Flyway, controle de versão do banco:**
- Os scripts ficam em `db/migration`, com o nome `V<número>__descricao.sql`.
- Ao subir, o Flyway olha a tabela `flyway_schema_history`, vê quais versões já rodaram e executa só as novas, em ordem.
- **Nunca se edita um script já aplicado**, porque o Flyway guarda um checksum e falha se o arquivo mudar. Para mudar o banco, cria-se uma `V3__...sql`.

```properties
spring.jpa.hibernate.ddl-auto=validate
```
**Antes:** `update`, em que o Hibernate criava e alterava as tabelas sozinho, sem histórico e sem revisão.
**Agora:** `validate`, em que o Hibernate **só confere** se as entidades batem com as tabelas. Se não baterem, a aplicação **não sobe**: o erro aparece cedo.

```properties
spring.flyway.baseline-on-migrate=true
spring.flyway.baseline-version=1
```
O Neon **já tinha** as tabelas, criadas antes pelo Hibernate. O baseline diz ao Flyway: *"considere que este banco já está na V1; não rode a V1, rode só da V2 em diante"*. Em um banco novo e vazio, a V1 roda normalmente e cria tudo.

**V1:** copia **exatamente** o esquema que o Hibernate tinha criado, inclusive nomes estranhos como `colaboradors` e `materials`. Mudar os nomes quebraria o banco existente.

**V2, índices:**
```sql
create index if not exists idx_pedidos_status        on pedidos (status);
create index if not exists idx_pedidos_cliente       on pedidos (cliente_id);
create index if not exists idx_pedidos_prazo_entrega on pedidos (prazo_entrega);
create index if not exists idx_itempedidos_pedido    on itempedidos (pedido_id);
...
```
- Os três primeiros aceleram os **filtros da listagem**.
- Os outros aceleram o carregamento das coleções do pedido (`WHERE pedido_id = ?`).
- **O PostgreSQL não cria índice em chave estrangeira automaticamente**; só a chave primária ganha índice.

**Segurança:** o `application.properties` tem credenciais, por isso está no `.gitignore`. Quem clona o projeto copia o `application.properties.example` e preenche com os próprios dados.

---

### 3.9 Minha contribuição no domínio: `Pedido.removerItem()`

```java
public void removerItem(ItemPedido item) {
    Validacao.exigir(status == StatusPedido.RASCUNHO, "Somente no rascunho");      // 422
    Validacao.exigir(itens.remove(item), "Item não pertence ao pedido");            // 422
    materiaisConferidos = false;   // mudou o pedido → conferência precisa ser refeita
    tocar();                       // revisao++ → força o @Version a subir
}
```
Segue exatamente o padrão do `adicionarItem` já existente. Como a lista `itens` tem `orphanRemoval = true`, remover o item da lista faz o Hibernate gerar um `DELETE` no banco.

---

## 4. Regras do domínio que cada rota dispara

| Rota | Método do domínio | Bloqueia (422) se... |
|---|---|---|
| POST `/pedidos` | `new Pedido(...)` | atendente sem perfil ATENDIMENTO/PROPRIETARIO ou inativo |
| POST `/itens` | `adicionarItem` | pedido não está em RASCUNHO |
| DELETE `/itens/{itemId}` | `removerItem` | pedido não está em RASCUNHO |
| POST `/confirmar` | `confirmar` | não está em RASCUNHO **ou** não tem itens |
| POST `/conferencia-materiais` | `concluirConferencia` | perfil ≠ PRODUCAO, pedido encerrado ou material indisponível |
| POST `/producao/iniciar` | `iniciarProducao` | perfil ≠ PRODUCAO, status ≠ CONFIRMADO, materiais não conferidos ou alteração pendente |
| POST `/producao/finalizar` | `finalizarProducao` | perfil ≠ PRODUCAO, status ≠ EM_PRODUCAO ou alteração pendente |
| POST `/pagamentos` | `registrarPagamento` | perfil ≠ ADMINISTRACAO, ainda em RASCUNHO, encerrado ou **valor > saldo** |
| POST `/entregar` | `entregar` | perfil ≠ ENTREGA, status ≠ PRONTO, **saldo ≠ 0**, materiais não conferidos ou alteração pendente |
| POST `/cancelar` | `cancelar` | perfil ≠ ADMINISTRACAO, já encerrado ou **já tem pagamento** (estorne antes) |

> Em todas as rotas, o perfil **PROPRIETARIO** pode agir no lugar de qualquer outro.

**Máquina de estados:**
```
RASCUNHO ─confirmar─► CONFIRMADO ─iniciar─► EM_PRODUCAO ─finalizar─► PRONTO ─entregar─► ENTREGUE
   │                      │                      │                     │
   └──────────────────────┴───── cancelar ───────┴─────────────────────┴──► CANCELADO
```

**Caminho feliz completo (IDs do seed):**
1. `POST /api/pedidos` com `atendenteId: 1` → RASCUNHO
2. `POST /15/confirmar` → CONFIRMADO
3. `POST /15/conferencia-materiais` com `{colaboradorId: 2}` → materiaisConferidos = true
4. `POST /15/producao/iniciar` com `{colaboradorId: 2}` → EM_PRODUCAO
5. `POST /15/producao/finalizar` com `{colaboradorId: 2}` → PRONTO
6. `POST /15/pagamentos` com `{colaboradorId: 3, valor: 50.00, forma: "PIX"}` → saldo 0
7. `POST /15/entregar` com `{colaboradorId: 4}` → ENTREGUE

---

## 5. "O que acontece se...": cenários para treinar

Tente responder antes de ler a resposta.

**1. Mando `quantidade: 0` num item.**
> O `@Positive` do `ItemPedidoRequest` falha → **400** "quantidade: deve ser maior que 0". O service nem é chamado.

**2. Mando `prazoEntrega: "02/12/2026"`.**
> O Jackson não consegue converter para `LocalDate` (espera `yyyy-MM-dd`) → `HttpMessageNotReadableException` → **400** "Requisição mal formada".

**3. Mando `canal: "TIKTOK"`.**
> O enum não existe → **400** "Requisição mal formada".

**4. Busco `GET /api/pedidos/999`.**
> `findById` devolve vazio → `RecursoNaoEncontradoException` → **404** "Pedido 999 não encontrado".

**5. Cadastro pedido com `atendenteId: 2` (Bruno, da Produção).**
> O construtor de `Pedido` chama `autor(atendente, ATENDIMENTO)`; Bruno é PRODUCAO → `IllegalStateException` → **422** "Colaborador não autorizado".

**6. Tento entregar com saldo de R$ 10 pendente.**
> `Pedido.entregar` verifica `saldo().signum() == 0` → falha → **422** "Pedido não liberado para entrega". A transação faz rollback e nada muda.

**7. Pago R$ 60 num pedido de R$ 50.**
> `registrarPagamento` verifica `valor <= saldo` → **422** "Pagamento excede saldo".

**8. Adiciono item num pedido CONFIRMADO.**
> `adicionarItem` exige RASCUNHO → **422** "Somente no rascunho".

**9. Confirmo um pedido sem itens.**
> **422** "Pedido sem itens ou já confirmado".

**10. Cancelo sem mandar `motivo`.**
> O DTO aceita, porque `motivo` é opcional ali. No domínio, se o pedido está aberto, o colaborador é ADMINISTRACAO e não há pagamento, chega em `Validacao.texto(motivo)` → `IllegalArgumentException` → **400** "Texto obrigatório".

**11. Cancelo um pedido que já recebeu pagamento.**
> **422** "Estorne pagamentos antes de cancelar".

**12. `GET /api/pedidos?atrasado=true&status=CONFIRMADO`.**
> Duas Specifications combinadas com AND: confirmados **e** com prazo vencido.

**13. `GET /api/pedidos?status=QUALQUER`.**
> Não converte para o enum → `MethodArgumentTypeMismatchException` → **400**.

**14. Removo o item 31 pelo pedido 16, mas o item é do pedido 15.**
> O service procura o item só na lista do pedido 16 e não acha → **404** "Item 31 não encontrado".

**15. Duas requisições alteram o mesmo pedido ao mesmo tempo.**
> A segunda encontra `versao` desatualizada → **409** "Conflito de concorrência".

---

## 6. Perguntas prováveis do professor, com respostas

**P: Por que a regra de negócio está na entidade e não no service?**
R: É o modelo de **domínio rico**. A entidade protege a si mesma: não existe `setStatus()`, e só se muda o estado por métodos que validam. Assim, nenhum caminho (API, teste, código futuro) consegue deixar o pedido inválido. Se a regra estivesse no service, outro service poderia esquecer de verificá-la. O service fica fino: carrega, delega, salva.

**P: O que é um agregado?**
R: Um grupo de objetos tratado como uma unidade, com uma **raiz** que controla o acesso. Aqui a raiz é `Pedido`, e itens, pagamentos, alterações e materiais só mudam por ele. Por isso há só um repositório (`PedidoRepository`) e os filhos são salvos por cascade.

**P: Para que servem os DTOs?**
R: Separam o contrato da API do modelo do banco, evitam problemas de LAZY e de loop na serialização, escondem campos internos, permitem validar a entrada com Bean Validation e incluem campos calculados (`total`, `saldo`, `atrasado`).

**P: O que o `@Transactional` garante?**
R: Atomicidade: todas as operações do método são gravadas juntas ou nenhuma é. Se uma exceção (unchecked) for lançada, é feito rollback. O `readOnly = true` otimiza as leituras.

**P: Por que `open-in-view=false`?**
R: Com `true`, a sessão do Hibernate ficaria aberta até a resposta HTTP terminar, e consultas LAZY poderiam acontecer escondidas no controller ou na serialização. Com `false`, todo acesso ao banco acontece **dentro do service**, de forma explícita e previsível. Por isso o DTO é montado no service.

**P: Por que `saveAndFlush`?**
R: Força o SQL a ir para o banco na hora. Os itens novos recebem `id` antes de montar a resposta, e conflitos de versão aparecem dentro do método.

**P: Qual a diferença entre 400 e 422?**
R: 400 indica dado malformado ou inválido em si. 422 indica dado válido que o **estado atual** do pedido não permite. No código, `IllegalArgumentException` vira 400 e `IllegalStateException` vira 422.

**P: Como funciona o tratamento de erros?**
R: Um `@RestControllerAdvice` central captura as exceções de todos os controllers e as converte em ProblemDetail (RFC 9457), com o status adequado. Não há `try/catch` nas camadas: o domínio lança e o tratador traduz.

**P: Por que Flyway?**
R: Para versionar o esquema do banco igual ao código: cada mudança é um script numerado, revisável e reproduzível em qualquer ambiente. Antes, o Hibernate (`update`) alterava o banco sozinho, sem histórico. Agora o Hibernate só valida (`validate`).

**P: O que é o baseline?**
R: O banco do Neon já existia, criado pelo Hibernate. O baseline marca esse banco como "já na V1" sem executar o script, e as próximas migrations (V2 em diante) rodam normalmente.

**P: Por que criar índices na V2?**
R: Para acelerar os filtros da listagem (status, cliente, prazo) e o carregamento das coleções pelo `pedido_id`. O PostgreSQL não indexa chaves estrangeiras automaticamente.

**P: O que é Specification e por que usar?**
R: Uma forma de montar o `WHERE` dinamicamente, combinando condições. Cada filtro devolve `null` se o parâmetro não veio, e o `allOf` ignora os nulos. Evita criar um método para cada combinação de filtros.

**P: Como o sistema lida com acessos simultâneos?**
R: Com **lock otimista** via `@Version`. Cada UPDATE confere a versão; se outra transação alterou o pedido antes, 0 linhas são atualizadas, o Hibernate lança exceção e a API devolve 409. O `tocar()` garante que a versão suba mesmo quando só uma tabela filha muda.

**P: Por que existem rotas de produção e pagamento num "CRUD de encomendas"?**
R: Porque a **entrega** exige pedido PRONTO e quitado. Sem as etapas anteriores, não seria possível testar a entrega de ponta a ponta.

**P: O sistema tem autenticação?**
R: Não. O `colaboradorId` vem no corpo e o domínio só verifica se aquele colaborador tem o perfil certo. É uma **regra de negócio**, não segurança: qualquer pessoa poderia informar o ID de outra. Autenticação (Spring Security/JWT) está prevista para uma etapa futura.

**P: Por que usar `BigDecimal` para dinheiro?**
R: `double` tem erro de arredondamento binário (`0.1 + 0.2 = 0.30000000000000004`). O `BigDecimal` é exato. O domínio ainda usa `setScale(2, RoundingMode.UNNECESSARY)`, que **recusa** valores com mais de 2 casas em vez de arredondar sem avisar.

**P: Por que injeção pelo construtor?**
R: Os campos ficam `final` (imutáveis), as dependências ficam explícitas e dá para instanciar a classe em testes sem Spring, passando mocks no construtor.

---

## 7. Limitações conhecidas (melhor eu citar antes que perguntem)

| Limitação | Por que existe | Como resolveria |
|---|---|---|
| Sem autenticação; `colaboradorId` vem no corpo | Fora do escopo desta etapa | Spring Security + JWT; o colaborador viria do token |
| `/confirmar` não exige colaborador | O método do domínio não recebe autor | Adicionar `Colaborador` em `confirmar()` com perfil ATENDIMENTO |
| Listagem com N+1 consultas (LAZY por pedido) | Volume pequeno nesta fase | `@EntityGraph` ou `JOIN FETCH` no repository; paginação |
| Sem rotas de alteração, materiais e estorno | O domínio tem, mas não estavam no escopo da minha parte | Novas rotas seguindo o mesmo padrão carregar → delegar → salvar |
| Testes cobrem domínio e persistência, não a API | Prioridade foi o domínio | Testes com `MockMvc` verificando status e JSON |
| Testes usam H2, não PostgreSQL | Rodam sem banco externo | Testcontainers com PostgreSQL real, exercitando o Flyway |
| Clientes e colaboradores só via seed | Outro módulo do grupo | Rotas de cadastro próprias |

---

## 8. Glossário rápido

| Termo | Em uma frase |
|---|---|
| **REST** | Estilo de API em que URLs são recursos e verbos HTTP são ações |
| **DTO** | Objeto só para transportar dados entre a API e o cliente |
| **Record** | Classe Java imutável e compacta, ideal para DTO |
| **Bean Validation** | Anotações (`@NotNull`, `@Positive`) que validam objetos |
| **JPA / Hibernate** | Mapeia classes Java para tabelas (ORM) |
| **Spring Data** | Gera repositórios a partir de interfaces |
| **LAZY** | Relação carregada só quando acessada |
| **Cascade** | Operação no pai propaga para os filhos (salvar pedido salva itens) |
| **orphanRemoval** | Filho removido da lista é apagado do banco |
| **Agregado / raiz** | Grupo de entidades alterado só pela entidade principal |
| **Domínio rico** | Entidade com comportamento e regras, não só dados |
| **Transação** | Conjunto de operações tudo-ou-nada |
| **Lock otimista** | Detecta conflito pela versão no UPDATE, sem travar a linha |
| **Specification** | Condição de consulta combinável e dinâmica |
| **ProblemDetail** | Formato padrão de erro HTTP (RFC 9457) |
| **Flyway** | Versionamento do esquema do banco por scripts |
| **Baseline** | Marca um banco existente como já estando em certa versão |
| **Seed** | Dados iniciais inseridos automaticamente |
| **Pool de conexões (Hikari)** | Reaproveita conexões abertas com o banco |

---

## 9. Checklist final antes da prova

- [ ] Sei contar a viagem de um `POST /api/pedidos` do JSON até o banco (seção 2)
- [ ] Sei o padrão do service: **carregar → delegar → salvar**
- [ ] Sei por que a regra fica no `Pedido` e não no service
- [ ] Sei a tabela de rotas e o caminho feliz até ENTREGUE
- [ ] Sei a diferença entre 400, 404, 409 e 422 e qual exceção gera cada uma
- [ ] Sei explicar Flyway, `validate`, baseline e os índices da V2
- [ ] Sei explicar Specification e o truque do `null`
- [ ] Sei explicar `@Transactional`, `open-in-view=false` e `saveAndFlush`
- [ ] Sei responder os 15 cenários da seção 5 sem olhar
- [ ] Sei citar as limitações e como resolveria cada uma
