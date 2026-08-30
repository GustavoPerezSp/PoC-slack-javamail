package perez.gustavo;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;

public class NotificadorApp {

    private static final String SLACK_WEBHOOK_URL = System.getenv("SLACK_WEBHOOK_URL");
    private static final String EMAIL_REMETENTE = System.getenv("EMAIL_REMETENTE");
    private static final String SENHA_APP = System.getenv("SENHA_APP");

    public static void main(String[] args) throws Exception {

        if (SLACK_WEBHOOK_URL == null || EMAIL_REMETENTE == null || SENHA_APP == null) {
            System.err.println("ERRO FATAL: Variáveis de ambiente não configuradas!");
            System.exit(1);
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);


        server.createContext("/api/notificar", exchange -> {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");

            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if ("POST".equals(exchange.getRequestMethod())) {
                try {
                    java.io.InputStreamReader isr = new java.io.InputStreamReader(exchange.getRequestBody(), "utf-8");

                    com.google.gson.JsonObject dados = new com.google.gson.Gson().fromJson(isr, com.google.gson.JsonObject.class);

                    String mensagem = dados.get("mensagem").getAsString();
                    boolean enviarSlack = dados.get("enviarSlack").getAsBoolean();
                    boolean enviarEmail = dados.get("enviarEmail").getAsBoolean();

                    if (enviarSlack) {
                        enviarParaSlack(mensagem);
                    }

                    if (enviarEmail) {
                        String emailDestino = dados.get("emailDestinatario").getAsString();
                        enviarParaEmail(emailDestino, mensagem);
                    }

                    System.out.println("--- NOVO PEDIDO RECEBIDO ---");
                    System.out.println("Mensagem: " + mensagem);
                    System.out.println("Slack: " + enviarSlack + " | E-mail: " + enviarEmail);


                    String resposta = "{\"status\": \"sucesso\"}";
                    exchange.sendResponseHeaders(200, resposta.getBytes().length);
                    java.io.OutputStream os = exchange.getResponseBody();
                    os.write(resposta.getBytes());
                    os.close();

                } catch (Exception e) {
                    e.printStackTrace();
                    exchange.sendResponseHeaders(500, -1);
                }
            } else {
                exchange.sendResponseHeaders(405, -1);
            }
        });


        server.setExecutor(null);
        server.start();
        System.out.println("Servidor base rodando na porta 8080!");
    }


    private static void enviarParaSlack(String mensagem) throws Exception {
        com.google.gson.JsonObject payload = new com.google.gson.JsonObject();
        payload.addProperty("text", mensagem);

        java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(SLACK_WEBHOOK_URL))
                .header("Content-Type", "application/json")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        java.net.http.HttpClient.newHttpClient().send(request, java.net.http.HttpResponse.BodyHandlers.ofString());

        System.out.println("✅ Notificação disparada para o Slack!");
    }


    private static void enviarParaEmail(String destinatario, String mensagemTexto) throws Exception {
        java.util.Properties props = new java.util.Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");

        javax.mail.Session session = javax.mail.Session.getInstance(props, new javax.mail.Authenticator() {
            protected javax.mail.PasswordAuthentication getPasswordAuthentication() {
                return new javax.mail.PasswordAuthentication(EMAIL_REMETENTE, SENHA_APP);
            }
        });

        javax.mail.Message message = new javax.mail.internet.MimeMessage(session);
        message.setFrom(new javax.mail.internet.InternetAddress(EMAIL_REMETENTE));
        message.setRecipients(javax.mail.Message.RecipientType.TO, javax.mail.internet.InternetAddress.parse(destinatario));
        message.setSubject("Nova Notificação (PoC Slack JavaMail)");
        message.setText(mensagemTexto);

        javax.mail.Transport.send(message);

        System.out.println("✅ E-mail enviado com sucesso para " + destinatario);
    }


}