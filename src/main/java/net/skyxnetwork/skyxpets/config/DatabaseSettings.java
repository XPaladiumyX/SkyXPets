package net.skyxnetwork.skyxpets.config;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public record DatabaseSettings(String host, int port, String database, String username, String password, int poolSize, long connectionTimeoutMs, boolean useSsl) {
   public String jdbcUrl() {
      String encodedDatabase = URLEncoder.encode(this.database, StandardCharsets.UTF_8).replace("+", "%20");
      return "jdbc:mariadb://" + this.host + ":" + this.port + "/" + encodedDatabase + "?sslMode=" + (this.useSsl ? "verify-full" : "disable");
   }

   @Override
   public String toString() {
      return "DatabaseSettings[host=" + this.host + ", port=" + this.port + ", database=" + this.database + "]";
   }
}
