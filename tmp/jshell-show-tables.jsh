var conn = java.sql.DriverManager.getConnection("jdbc:mysql://localhost:3306/kofre_dev?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC", "root", "Maria@997982503#282504.");
var rs = conn.createStatement().executeQuery("show tables like 'trans%'");
while (rs.next()) { System.out.println(rs.getString(1)); }
conn.close();
/exit
