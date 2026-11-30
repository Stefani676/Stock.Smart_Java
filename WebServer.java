import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Servidor web do StockSmart.
 * Usa as mesmas classes de StockSmart.java (Estoque, Produto, observadores...)
 * e expõe uma API JSON consumida pela interface em web/.
 *
 * Compilar: javac -encoding UTF-8 StockSmart.java WebServer.java
 * Executar: java WebServer   (depois abra http://localhost:8080)
 */
public class WebServer {
    static final int PORTA = 8080;
    static final Path PASTA_WEB = Paths.get("web");
    static final Estoque estoque = StockSmart.estoque;
    static final PainelAlertas painel = StockSmart.painel;
    static final Reposicao reposicao = StockSmart.reposicao;

    public static void main(String[] args) throws IOException {
        StockSmart.carregarDados();
        estoque.adicionarObservador(painel);
        estoque.adicionarObservador(reposicao);
        estoque.verificarTodos();

        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", PORTA), 0);
        server.createContext("/api/estado", ex -> responder(ex, 200, estadoJson()));
        server.createContext("/api/cadastrar", ex -> acao(ex, WebServer::cadastrar));
        server.createContext("/api/entrada", ex -> acao(ex, WebServer::entrada));
        server.createContext("/api/saida", ex -> acao(ex, WebServer::saida));
        server.createContext("/api/desativar", ex -> acao(ex, WebServer::desativar));
        server.createContext("/", WebServer::arquivoEstatico);
        server.start();
        System.out.println("StockSmart Web rodando em http://localhost:" + PORTA);
    }

    // ---------- Ações ----------

    interface Acao {
        String executar(Map<String, String> f);
    }

    static String cadastrar(Map<String, String> f) {
        String tipo = obrigatorio(f, "tipo");
        String codigo = obrigatorio(f, "codigo").toUpperCase();
        String nome = obrigatorio(f, "nome");
        double preco = numero(f, "preco");
        int qtd = inteiro(f, "quantidade");
        int minimo = inteiro(f, "minimo");

        Produto p;
        switch (tipo) {
            case "1":
                LocalDate validade = LocalDate.parse(obrigatorio(f, "validade"), DateTimeFormatter.ISO_LOCAL_DATE);
                p = new Alimento(codigo, nome, preco, qtd, minimo, validade);
                break;
            case "2":
                p = new Vestuario(codigo, nome, preco, qtd, minimo,
                        f.getOrDefault("tamanho", "").trim(), f.getOrDefault("cor", "").trim());
                break;
            case "3":
                p = new Eletronico(codigo, nome, preco, qtd, minimo, inteiro(f, "garantia"));
                break;
            default:
                throw new IllegalArgumentException("Tipo inválido.");
        }
        estoque.cadastrar(p);
        return "Produto " + p.getNome() + " cadastrado!";
    }

    static String entrada(Map<String, String> f) {
        Produto p = estoque.buscar(obrigatorio(f, "codigo"));
        estoque.registrarEntrada(p, inteiro(f, "quantidade"), responsavel(f));
        return "Entrada registrada. Estoque atual de " + p.getNome() + ": " + p.getQuantidade();
    }

    static String saida(Map<String, String> f) {
        Produto p = estoque.buscar(obrigatorio(f, "codigo"));
        int t = inteiro(f, "tipo");
        if (t < 1 || t > 3) {
            throw new IllegalArgumentException("Tipo de saída inválido.");
        }
        estoque.registrarSaida(p, inteiro(f, "quantidade"), TipoMovimentacao.values()[t], responsavel(f));
        return "Saída registrada. Estoque atual de " + p.getNome() + ": " + p.getQuantidade();
    }

    static String desativar(Map<String, String> f) {
        Produto p = estoque.buscar(obrigatorio(f, "codigo"));
        estoque.desativar(p);
        return p.getNome() + " foi desativado. O histórico foi mantido.";
    }

    // ---------- JSON ----------

    static String estadoJson() {
        StringBuilder sb = new StringBuilder("{");

        sb.append("\"produtos\":[");
        double valorTotal = 0;
        List<Produto> produtos = estoque.getProdutos();
        for (int i = 0; i < produtos.size(); i++) {
            Produto p = produtos.get(i);
            int saidas = 0;
            for (Movimentacao m : estoque.getHistorico()) {
                if (m.getProduto() == p && m.getTipo() != TipoMovimentacao.ENTRADA) {
                    saidas += m.getQuantidade();
                }
            }
            if (p.isAtivo()) valorTotal += p.getPreco() * p.getQuantidade();
            if (i > 0) sb.append(',');
            sb.append('{')
              .append("\"codigo\":").append(str(p.getCodigo())).append(',')
              .append("\"nome\":").append(str(p.getNome())).append(',')
              .append("\"categoria\":").append(str(p.getCategoria())).append(',')
              .append("\"preco\":").append(p.getPreco()).append(',')
              .append("\"quantidade\":").append(p.getQuantidade()).append(',')
              .append("\"minimo\":").append(p.getQuantidadeMinima()).append(',')
              .append("\"ativo\":").append(p.isAtivo()).append(',')
              .append("\"situacao\":").append(str(p.getSituacao())).append(',')
              .append("\"verificacao\":").append(str(p.verificar())).append(',')
              .append("\"totalSaidas\":").append(saidas)
              .append('}');
        }
        sb.append("],");

        sb.append("\"alertas\":[");
        boolean primeiro = true;
        for (String a : painel.getAlertas()) {
            if (!primeiro) sb.append(',');
            sb.append(str(a));
            primeiro = false;
        }
        sb.append("],");

        sb.append("\"reposicao\":[");
        List<Produto> lista = reposicao.getLista();
        for (int i = 0; i < lista.size(); i++) {
            Produto p = lista.get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"codigo\":").append(str(p.getCodigo()))
              .append(",\"nome\":").append(str(p.getNome()))
              .append(",\"atual\":").append(p.getQuantidade())
              .append(",\"minimo\":").append(p.getQuantidadeMinima())
              .append(",\"comprar\":").append(reposicao.quantidadeSugerida(p))
              .append('}');
        }
        sb.append("],");

        sb.append("\"historico\":[");
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        List<Movimentacao> hist = estoque.getHistorico();
        for (int i = 0; i < hist.size(); i++) {
            Movimentacao m = hist.get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"data\":").append(str(m.getData().format(fmt)))
              .append(",\"tipo\":").append(str(m.getTipo().name()))
              .append(",\"produto\":").append(str(m.getProduto().getNome()))
              .append(",\"quantidade\":").append(m.getQuantidade())
              .append(",\"saldo\":").append(m.getSaldo())
              .append(",\"responsavel\":").append(str(m.getResponsavel()))
              .append('}');
        }
        sb.append("],");

        sb.append("\"valorTotal\":").append(Math.round(valorTotal * 100) / 100.0);
        sb.append('}');
        return sb.toString();
    }

    static String str(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    // ---------- HTTP ----------

    static void acao(HttpExchange ex, Acao acao) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            responder(ex, 405, "{\"erro\":\"Use POST.\"}");
            return;
        }
        String corpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        try {
            String msg = acao.executar(lerFormulario(corpo));
            responder(ex, 200, "{\"mensagem\":" + str(msg) + "}");
        } catch (DateTimeParseException e) {
            responder(ex, 400, "{\"erro\":\"Data inválida.\"}");
        } catch (RuntimeException e) {
            responder(ex, 400, "{\"erro\":" + str(String.valueOf(e.getMessage())) + "}");
        }
    }

    static void responder(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    static void arquivoEstatico(HttpExchange ex) throws IOException {
        String caminho = ex.getRequestURI().getPath();
        if (caminho.equals("/")) caminho = "/index.html";
        Path arquivo = PASTA_WEB.resolve(caminho.substring(1)).normalize();

        if (!arquivo.startsWith(PASTA_WEB) || !Files.isRegularFile(arquivo)) {
            byte[] msg = "Não encontrado".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(404, msg.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(msg); }
            return;
        }

        String nome = arquivo.getFileName().toString();
        String tipo = nome.endsWith(".html") ? "text/html; charset=utf-8"
                : nome.endsWith(".css") ? "text/css; charset=utf-8"
                : nome.endsWith(".js") ? "application/javascript; charset=utf-8"
                : "application/octet-stream";
        byte[] bytes = Files.readAllBytes(arquivo);
        ex.getResponseHeaders().set("Content-Type", tipo);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    static Map<String, String> lerFormulario(String corpo) {
        Map<String, String> mapa = new HashMap<>();
        if (corpo.isEmpty()) return mapa;
        for (String par : corpo.split("&")) {
            String[] kv = par.split("=", 2);
            String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String v = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            mapa.put(k, v);
        }
        return mapa;
    }

    static String obrigatorio(Map<String, String> f, String campo) {
        String v = f.getOrDefault(campo, "").trim();
        if (v.isEmpty()) throw new IllegalArgumentException("Campo obrigatório: " + campo);
        return v;
    }

    static int inteiro(Map<String, String> f, String campo) {
        try {
            return Integer.parseInt(obrigatorio(f, campo));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Digite um número inteiro em " + campo + ".");
        }
    }

    static double numero(Map<String, String> f, String campo) {
        try {
            return Double.parseDouble(obrigatorio(f, campo).replace(",", "."));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Digite um valor válido em " + campo + ".");
        }
    }

    static String responsavel(Map<String, String> f) {
        String r = f.getOrDefault("responsavel", "").trim();
        return r.isEmpty() ? "Web" : r;
    }
}
