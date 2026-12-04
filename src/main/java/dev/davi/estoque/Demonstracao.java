package dev.davi.estoque;

public class Demonstracao {

    public static void main(String[] args) {
        ServicoDeReserva servico = new ServicoDeReserva(new BancoDeDados("demo"));
        servico.cadastrarProduto("CAMISA-P", 3);

        Reserva primeira = servico.reservar("pedido-1", "CAMISA-P", 2);
        Reserva repetida = servico.reservar("pedido-1", "CAMISA-P", 2);
        System.out.println("Primeira reserva " + primeira.id() + " e repetida " + repetida.id());
        System.out.println("Disponivel " + servico.disponivel("CAMISA-P"));

        try {
            servico.reservar("pedido-2", "CAMISA-P", 2);
        } catch (EstoqueInsuficienteException erro) {
            System.out.println(erro.getMessage());
        }

        servico.cancelar(primeira.id());
        System.out.println("Disponivel depois do cancelamento " + servico.disponivel("CAMISA-P"));
    }
}
