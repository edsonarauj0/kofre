import pdfplumber
path = r"C:\Users\Edson\Downloads\Fatura 06-2026.pdf"
with pdfplumber.open(path) as pdf:
    print('pages', len(pdf.pages))
    for i, page in enumerate(pdf.pages[:3], start=1):
        print('\n--- PAGE', i, '---')
        text = page.extract_text() or ''
        print(text[:6000])
