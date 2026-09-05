var conn = java.sql.DriverManager.getConnection("jdbc:mysql://localhost:3306/kofre_dev?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC", "root", "Maria@997982503#282504.");
String sql = "select id, nome, limite_credito, dia_fechamento, dia_vencimento from contas where id = '106fa082-6307-478a-8777-9d414f7d23c0'";
var rs = conn.createStatement().executeQuery(sql);
while (rs.next()) { System.out.println(rs.getString(1)+" | "+rs.getString(2)+" | "+rs.getBigDecimal(3)+" | fechamento="+rs.getObject(4)+" | venc="+rs.getObject(5)); }
conn.close();
/exit
