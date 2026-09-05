var conn = java.sql.DriverManager.getConnection("jdbc:mysql://localhost:3306/kofre_dev?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC", "root", "Maria@997982503#282504.");
var q1 = conn.prepareStatement("select count(*) from transacoes where conta_id = ? and excluido = false and observacao like ?");
q1.setString(1, "106fa082-6307-478a-8777-9d414f7d23c0");
q1.setString(2, "Importado da fatura 2026-06%");
var r1 = q1.executeQuery(); r1.next(); System.out.println("transacoes_ativas_restantes=" + r1.getInt(1));
var q2 = conn.prepareStatement("select excluido from importacoes_fatura_cartao where id = ?");
q2.setString(1, "452a5206-2b16-46a9-b885-1e4fc7bf9548");
var r2 = q2.executeQuery(); r2.next(); System.out.println("importacao_excluida=" + r2.getBoolean(1));
var q3 = conn.prepareStatement("select count(*) from importacoes_fatura_cartao_itens where importacao_id = ? and excluido = false");
q3.setString(1, "452a5206-2b16-46a9-b885-1e4fc7bf9548");
var r3 = q3.executeQuery(); r3.next(); System.out.println("itens_historico_ativos_restantes=" + r3.getInt(1));
conn.close();
/exit
