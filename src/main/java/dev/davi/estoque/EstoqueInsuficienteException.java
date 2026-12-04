package dev.davi.estoque;

public class EstoqueInsuficienteException extends RuntimeException {
    public EstoqueInsuficienteException(String sku, int pedido) {
        super("Estoque insuficiente para " + sku + " ao pedir " + pedido);
    }
}
