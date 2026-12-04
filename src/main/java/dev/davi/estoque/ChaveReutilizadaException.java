package dev.davi.estoque;

public class ChaveReutilizadaException extends RuntimeException {
    public ChaveReutilizadaException(String chave) {
        super("A chave " + chave + " ja foi usada com outro pedido");
    }
}
