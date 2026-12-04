package dev.davi.estoque;

public record Reserva(long id, String chave, String sku, int quantidade, String status) {
}
