# Dosya Yükleme

## Akış
1. POST /files/... → presigned URL al
2. PUT <uploadUrl> → S3'e yükle (side)
3. POST /files/.../{id}/confirm → onayla

## Profil
Aynı akış. Client WebP'ye çevirmeli. Eski foto otomatik temizlenir.

## Kısıtlar
| Kural | Değer |
|-------|-------|
| Max boyut | 50 MB |
| Türler | PDF, PNG, JPEG, GIF, WebP, CSV, DOCX, PPTX |
| Profil | Sadece PNG, JPEG, GIF, WebP |
| Dosya adı | Max 30 karakter |
| Upload URL | 5dk |
| Download URL | 15dk |
| Confirm | 5dk, yoksa cleanup |

## Yetki
Upload: ACCEPTED katılımcı (debate), herkes (profil)
Delete: Dosya sahibi

Detay: Swagger → Files
