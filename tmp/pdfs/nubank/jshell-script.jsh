/env -class-path C:\Users\Edson\.m2\repository\org\apache\pdfbox\pdfbox\2.0.30\pdfbox-2.0.30.jar;C:\Users\Edson\.m2\repository\org\apache\pdfbox\fontbox\2.0.30\fontbox-2.0.30.jar;C:\Users\Edson\.m2\repository\commons-logging\commons-logging\1.2\commons-logging-1.2.jar
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.text.*;
var path = "C:/Users/Edson/Downloads/Nubank_2026-06-23.pdf";
try (var doc = PDDocument.load(new java.io.File(path))) {
  var text = new PDFTextStripper().getText(doc);
  var lines = text.lines().map(String::trim).filter(s -> !s.isBlank()).toList();
  for (int i = 0; i < lines.size(); i++) {
    var line = lines.get(i);
    if (line.contains("TRANSA") || line.contains("Drogaria") || line.contains("Itabaiana") || line.contains("Pagamento em") || line.contains("Pagamentos e Financiamentos") || line.contains("Picpay*Edson")) {
      System.out.println((i+1)+":"+line);
      if (i+1 < lines.size()) System.out.println("  next:" + lines.get(i+1));
      if (i+2 < lines.size()) System.out.println("  next2:" + lines.get(i+2));
    }
  }
}
/exit
