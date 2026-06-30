import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import java.nio.file.*;
var path = Paths.get("C:/Users/Edson/Downloads/ACFrOgCaex91hK2EFTZwuTV0BKyX2Nazrd0p9DOk8GCxWsPenfiWdM-jzN1p4jmUXHmQJ6n1AdDFhIHWaq4IkSGiWs8W8NOAAtSsmpwTyDdbeg9JoM6wW2gCGTPU-OcMJwB8FjXoKt6RM1VK8pjxBO81uVZWb1Gs9L6dOYQU9Q==.pdf");
try (var doc = PDDocument.load(Files.readAllBytes(path))) {
  var text = new PDFTextStripper().getText(doc);
  System.out.println(text);
}
/exit
