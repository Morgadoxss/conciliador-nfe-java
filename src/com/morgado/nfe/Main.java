package com.morgado.nfe;

import com.morgado.nfe.Models.ResultadoConciliacao;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class Main {
    private Main() {}

    public static void main(String[] args) throws Exception {
        Path xmlDir = Path.of("data/xml");
        Path pedidosCsv = Path.of("data/pedidos.csv");
        Path outputDir = Path.of("output");
        Path docsDir = Path.of("docs");

        ConciliadorService service = new ConciliadorService();
        List<ResultadoConciliacao> results = service.conciliarPasta(xmlDir, pedidosCsv);
        ReportExporter.exportAll(results, outputDir, docsDir);

        long conferidas = results.stream().filter(r -> "Conferida".equals(r.status())).count();
        long divergentes = results.stream().filter(r -> "Divergente".equals(r.status())).count();
        long pendentes = results.stream().filter(r -> "Pendente".equals(r.status())).count();

        System.out.printf("Conciliacao concluida: %d notas (%d conferidas, %d divergentes, %d pendentes)%n",
                results.size(), conferidas, divergentes, pendentes);
        System.out.println("Gerados: output/conciliacao.csv, output/conciliacao.sql, output/conciliacao.json, docs/index.html");

        if (args.length >= 1 && "--serve".equals(args[0])) {
            int port = args.length >= 2 ? Integer.parseInt(args[1]) : 8080;
            startServer(port, docsDir.resolve("index.html"), ReportExporter.buildJson(results));
        }
    }

    private static void startServer(int port, Path htmlPath, String jsonPayload) throws IOException {
        byte[] jsonBytes = jsonPayload.getBytes(StandardCharsets.UTF_8);
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/conciliacao", ex -> {
            ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            ex.sendResponseHeaders(200, jsonBytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(jsonBytes);
            }
        });
        server.createContext("/", ex -> {
            byte[] html = Files.readAllBytes(htmlPath);
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            ex.sendResponseHeaders(200, html.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(html);
            }
        });
        server.start();
        System.out.println("Servidor ativo em http://localhost:" + port);
    }
}
