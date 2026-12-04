package dev.davi.estoque;

public class ProdutoNaoEncontradoException extends RuntimeException {
    public ProdutoNaoEncontradoException(String sku) {
        super("Produto nao encontrado " + sku);
    }
}
