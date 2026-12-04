# Reserva de Estoque

Serviço em Java que reserva unidades de um produto sem vender mais do que existe, mesmo quando vários pedidos chegam ao mesmo tempo.

## Problema

Quando duas pessoas compram a última unidade juntas, um código ingênuo lê o saldo, vê que há estoque e grava a baixa das duas. O resultado é saldo negativo. Este projeto mostra uma forma simples de evitar isso e testa o cenário com várias threads.

## Como funciona

A baixa do estoque é um único comando SQL condicional, que só altera a linha se o saldo for suficiente. O banco garante que dois comandos não passem juntos pela mesma linha. Se nenhuma linha for alterada, o serviço responde que não há estoque ou que o produto não existe.

Cada reserva recebe uma chave informada por quem chama. Se a mesma chave chegar de novo com o mesmo pedido, o serviço devolve a reserva já criada e não baixa o estoque outra vez. Se a chave chegar com um pedido diferente, o serviço recusa.

O cancelamento marca a reserva como cancelada e devolve a quantidade ao saldo na mesma transação. Cancelar duas vezes devolve uma vez só.

## Requisitos

Java 21 e Maven 3.9 ou superior. O banco é o H2 em memória, trazido pelo Maven.

## Execução

```
mvn test
```

A classe Demonstracao tem um método main com um exemplo de uso. Eu não a executei pela linha de comando, apenas os testes.

## Testes

São 11 testes de JUnit 5. Cobrem baixa simples, estoque insuficiente, produto inexistente, quantidade inválida, repetição de chave, chave reutilizada com outro pedido, cancelamento e cancelamento repetido. Dois testes usam threads. Um dispara 50 pedidos de uma unidade para um saldo de 10 e confere que exatamente 10 passam. O outro dispara 20 chamadas com a mesma chave e confere que o saldo cai uma vez só.

## Exemplo de uso

```java
ServicoDeReserva servico = new ServicoDeReserva(new BancoDeDados("loja"));
servico.cadastrarProduto("CAMISA-P", 3);
Reserva reserva = servico.reservar("pedido-1", "CAMISA-P", 2);
servico.cancelar(reserva.id());
```

## Decisões

Usei JDBC puro e SQL escrito à mão para deixar claro o que o banco faz. Não usei framework web porque o foco é a regra de concorrência. O H2 em memória deixa o teste rápido e sem instalação.

## Limitações

Os testes rodam em H2 e não em PostgreSQL. O comportamento de bloqueio é parecido, mas não idêntico, e eu não validei contra PostgreSQL. Não há API HTTP, autenticação nem expiração de reservas. A chave de idempotência não tem prazo de validade.

## Próximos passos

Rodar os mesmos testes contra PostgreSQL com contêiner, expor uma API simples e adicionar expiração de reservas não confirmadas.
