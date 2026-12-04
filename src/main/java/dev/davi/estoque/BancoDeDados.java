package dev.davi.estoque;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class BancoDeDados {

    private final String url;

    public BancoDeDados(String nome) {
        this.url = "jdbc:h2:mem:" + nome + ";DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000";
        criarTabelas();
    }

    public Connection abrir() throws SQLException {
        return DriverManager.getConnection(url);
    }

    private void criarTabelas() {
        try (Connection conexao = abrir(); Statement comando = conexao.createStatement()) {
            comando.execute("""
                    CREATE TABLE IF NOT EXISTS estoque (
                        sku VARCHAR(40) PRIMARY KEY,
                        disponivel INT NOT NULL CHECK (disponivel >= 0)
                    )
                    """);
            comando.execute("""
                    CREATE TABLE IF NOT EXISTS reserva (
                        id BIGINT AUTO_INCREMENT PRIMARY KEY,
                        chave VARCHAR(80) NOT NULL UNIQUE,
                        sku VARCHAR(40) NOT NULL,
                        quantidade INT NOT NULL CHECK (quantidade > 0),
                        status VARCHAR(12) NOT NULL
                    )
                    """);
        } catch (SQLException erro) {
            throw new IllegalStateException("Nao foi possivel criar as tabelas", erro);
        }
    }
}
