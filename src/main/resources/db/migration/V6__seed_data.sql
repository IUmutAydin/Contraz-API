-- ============================================================
-- SEED DATA — Password: "Password123" BCrypt (strength 10)
-- ============================================================

-- Role
INSERT INTO role (name, created_at, deleted) VALUES ('USER', NOW(), false)
ON CONFLICT (name) DO NOTHING;

-- Users (15)
INSERT INTO users (user_id, first_name, last_name, username, email, password, birth_date, account_locked, enabled, created_at, updated_at, deleted) OVERRIDING SYSTEM VALUE VALUES
    (1,  'Ahmet',    'Yılmaz',    'ahmet_y',      'ahmet@example.com',       '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1995-03-15', false, true, NOW() - interval '6 months', NULL, false),
    (2,  'Fatma',    'Sönmez',    'fatma_s',      'fatma@example.com',       '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1992-07-22', false, true, NOW() - interval '6 months', NULL, false),
    (3,  'Mehmet',   'Kaya',       'mehmet_k',     'mehmet@example.com',      '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1988-11-03', false, true, NOW() - interval '5 months', NULL, false),
    (4,  'Ayşe',     'Demir',      'ayse_d',       'ayse@example.com',        '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1997-01-18', false, true, NOW() - interval '5 months', NULL, false),
    (5,  'Ali',      'Öztürk',     'ali_o',        'ali@example.com',         '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1990-05-30', false, true, NOW() - interval '4 months', NULL, false),
    (6,  'Zeynep',   'Arslan',     'zeynep_a',     'zeynep@example.com',      '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1994-09-12', false, true, NOW() - interval '4 months', NULL, false),
    (7,  'Mustafa',  'Çelik',      'mustafa_c',    'mustafa@example.com',     '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1985-12-25', false, true, NOW() - interval '3 months', NULL, false),
    (8,  'Elif',     'Şahin',      'elif_s',       'elif@example.com',        '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1999-04-07', false, true, NOW() - interval '3 months', NULL, false),
    (9,  'Hasan',    'Yıldız',     'hasan_y',      'hasan@example.com',       '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1991-08-19', false, true, NOW() - interval '2 months', NULL, false),
    (10, 'Merve',    'Koç',        'merve_k',      'merve@example.com',       '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1996-02-14', false, true, NOW() - interval '2 months', NULL, false),
    (11, 'Emre',     'Aydın',      'emre_a',       'emre@example.com',        '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1993-06-28', false, true, NOW() - interval '1 month', NULL, false),
    (12, 'Selin',    'Özkan',      'selin_o',      'selin@example.com',       '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1998-10-10', false, true, NOW() - interval '1 month', NULL, false),
    (13, 'Burak',    'Erdoğan',    'burak_e',      'burak@example.com',       '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1987-03-03', false, true, NOW() - interval '15 days', NULL, false),
    (14, 'Deniz',    'Kara',       'deniz_k',      'deniz@example.com',       '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1995-07-17', false, true, NOW() - interval '15 days', NULL, false),
    (15, 'Cem',      'Polat',      'cem_p',        'cem@example.com',         '$2b$10$JQFFKbNYH6OVMvJafXisC.8bzNuWcF4ehAL1NmEow1mtKfN3QPt1W', '1990-11-29', false, true, NOW() - interval '7 days', NULL, false)
ON CONFLICT (email) DO NOTHING;

SELECT setval('users_user_id_seq', (SELECT COALESCE(MAX(user_id), 0) FROM users));

-- User roles
INSERT INTO user_role (user_id, role_id)
SELECT u.user_id, 1 FROM users u
ON CONFLICT (user_id, role_id) DO NOTHING;

-- User profiles (15)
INSERT INTO user_profiles (profile_id, user_id, bio, education, profile_picture_url, location, created_at, updated_at, deleted) OVERRIDING SYSTEM VALUE VALUES
    (1,  1,  'Yazılım mühendisi. AI etiği ve açık kaynak tutkunu.',       'Bilkent Üniversitesi, Bilgisayar Mühendisliği',   NULL, 'Ankara, Türkiye', NOW() - interval '6 months', NULL, false),
    (2,  2,  'Filozof ve yazar. Felsefe tartışmalarını severim.',         'Boğaziçi Üniversitesi, Felsefe',                  NULL, 'İstanbul, Türkiye', NOW() - interval '6 months', NULL, false),
    (3,  3,  'Ekonomist. Serbest piyasa savunucusu.',                     'ODTÜ, Ekonomi',                                    NULL, 'Ankara, Türkiye', NOW() - interval '5 months', NULL, false),
    (4,  4,  'Çevre aktivisti ve biyolog.',                               'Hacettepe Üniversitesi, Biyoloji',                NULL, 'İzmir, Türkiye', NOW() - interval '5 months', NULL, false),
    (5,  5,  'Girişimci. Teknoloji ve inovasyon meraklısı.',             'İTÜ, Endüstri Mühendisliği',                      NULL, 'İstanbul, Türkiye', NOW() - interval '4 months', NULL, false),
    (6,  6,  'Psikolog. İnsan davranışları üzerine çalışıyorum.',         'Koç Üniversitesi, Psikoloji',                     NULL, 'İstanbul, Türkiye', NOW() - interval '4 months', NULL, false),
    (7,  7,  'Hukukçu. Anayasa hukuku uzmanı.',                          'Ankara Üniversitesi, Hukuk',                      NULL, 'Ankara, Türkiye', NOW() - interval '3 months', NULL, false),
    (8,  8,  'Tıp öğrencisi. Biyoetik ile ilgileniyorum.',               'Hacettepe Üniversitesi, Tıp',                     NULL, 'Ankara, Türkiye', NOW() - interval '3 months', NULL, false),
    (9,  9,  'Tarihçi. Osmanlı ve Cumhuriyet dönemi araştırmacısı.',     'Marmara Üniversitesi, Tarih',                     NULL, 'İstanbul, Türkiye', NOW() - interval '2 months', NULL, false),
    (10, 10, 'Grafik tasarımcı. Sanat ve teknoloji kesişimi.',            'Mimar Sinan Güzel Sanatlar, Grafik Tasarım',      NULL, 'İstanbul, Türkiye', NOW() - interval '2 months', NULL, false),
    (11, 11, 'Veri bilimci. Machine learning tutkunu.',                   'Bilkent Üniversitesi, İstatistik',                NULL, 'Ankara, Türkiye', NOW() - interval '1 month', NULL, false),
    (12, 12, 'Eğitimci. Dil öğretimi üzerine çalışıyorum.',              'Boğaziçi Üniversitesi, Eğitim Bilimleri',         NULL, 'İstanbul, Türkiye', NOW() - interval '1 month', NULL, false),
    (13, 13, 'Gazeteci. Siyaset ve dış haberler.',                       'İstanbul Üniversitesi, İletişim',                 NULL, 'İstanbul, Türkiye', NOW() - interval '15 days', NULL, false),
    (14, 14, 'Mimar. Sürdürülebilir tasarım savunucusu.',                'ODTÜ, Mimarlık',                                  NULL, 'Ankara, Türkiye', NOW() - interval '15 days', NULL, false),
    (15, 15, 'Müzik prodüktörü. Dijital müzik endüstrisi analisti.',     'Berklee College of Music, Müzik Prodüksiyonu',    NULL, 'İstanbul, Türkiye', NOW() - interval '7 days', NULL, false)
ON CONFLICT DO NOTHING;

SELECT setval('user_profiles_profile_id_seq', (SELECT COALESCE(MAX(profile_id), 0) FROM user_profiles));

-- Tags (15)
INSERT INTO tags (tag_id, name, slug, usage_count, created_at) OVERRIDING SYSTEM VALUE VALUES
    (1,  'Yapay Zeka',           'yapay-zeka',           3, NOW() - interval '6 months'),
    (2,  'Felsefe',              'felsefe',              2, NOW() - interval '6 months'),
    (3,  'Ekonomi',              'ekonomi',              2, NOW() - interval '5 months'),
    (4,  'Çevre',                'cevre',                1, NOW() - interval '5 months'),
    (5,  'Teknoloji',            'teknoloji',            2, NOW() - interval '4 months'),
    (6,  'Siyaset',              'siyaset',              2, NOW() - interval '4 months'),
    (7,  'Eğitim',               'egitim',               1, NOW() - interval '3 months'),
    (8,  'Sağlık',               'saglik',               1, NOW() - interval '3 months'),
    (9,  'Hukuk',                'hukuk',                1, NOW() - interval '2 months'),
    (10, 'Tarih',                'tarih',                1, NOW() - interval '2 months'),
    (11, 'Bilim',                'bilim',                1, NOW() - interval '1 month'),
    (12, 'Sanat',                'sanat',                1, NOW() - interval '1 month'),
    (13, 'Etik',                 'etik',                 2, NOW() - interval '15 days'),
    (14, 'İnovasyon',            'inovasyon',            1, NOW() - interval '15 days'),
    (15, 'Sürdürülebilirlik',    'surdurulebilirlik',    1, NOW() - interval '7 days')
ON CONFLICT (name) DO NOTHING;

SELECT setval('tags_tag_id_seq', (SELECT COALESCE(MAX(tag_id), 0) FROM tags));

-- Debates (8)
INSERT INTO debates (debate_id, title, slug, description, topic, creator_id, status, format, visibility, language, max_participants, min_upvotes_to_win, scheduled_at, started_at, ended_at, duration_minutes, cover_image_url, rules, created_at, updated_at, deleted) OVERRIDING SYSTEM VALUE VALUES
    (1, 'Yapay Zeka İnsanlığı Kurtaracak mı?',
     'yapay-zeka-insanligi-kurtaracak-mi',
     'AI''nın insanlık üzerindeki uzun vadeli etkileri tartışılıyor.',
     'Yapay Zeka', 1, 'COMPLETED', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 3,
     NULL, NOW() - interval '5 days', NOW() - interval '5 days' + interval '1 hour', 60, NULL, 'Saygılı tartışma. Kişisel saldırı yasak.',
     NOW() - interval '10 days', NOW() - interval '5 days' + interval '1 hour', false),

    (2, 'Serbest Piyasa mı, Devlet Kontrolü mü?',
     'serbest-piyasa-mi-devlet-kontrolu-mu',
     'Ekonomik sistemlerin karşılaştırılmalı analizi.',
     'Ekonomi', 3, 'COMPLETED', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 5,
     NULL, NOW() - interval '3 days', NOW() - interval '3 days' + interval '1 hour', 60, NULL, 'Kaynak göstermek zorunlu.',
     NOW() - interval '7 days', NOW() - interval '3 days' + interval '1 hour', false),

    (3, 'İklim Değişikliği: Bireysel mi, Kurumsal mı?',
     'iklim-degisikligi-bireysel-mi-kurumsal-mi',
     'İklim krizinde sorumluluk kimde? Bireyler mi, şirketler mi?',
     'Çevre', 4, 'LIVE', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 3,
     NULL, NOW() - interval '30 minutes', NULL, 60, NULL, 'İstatistik kaynakları zorunlu.',
     NOW() - interval '2 days', NOW() - interval '30 minutes', false),

    (4, 'Sosyal Medya Özgürlük mü, Hapishane mi?',
     'sosyal-medya-ozgurluk-mu-hapishane-mi',
     'Sosyal medyanın bireysel özgürlükler üzerindeki etkisi.',
     'Teknoloji', 5, 'LIVE', 'TEAM', 'PUBLIC', 'tr', 4, 3,
     NULL, NOW() - interval '15 minutes', NULL, 90, NULL, NULL,
     NOW() - interval '1 day', NOW() - interval '15 minutes', false),

    (5, 'Evrensel Temel Gelir Uygulanabilir mi?',
     'evrensel-temel-gelir-uygulanabilir-mi',
     'UBI modelinin ekonomik ve sosyal sonuçları.',
     'Ekonomi', 3, 'SCHEDULED', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, 5,
     NOW() + interval '2 days', NULL, NULL, 60, NULL, 'Ekonomik veri kullanımına özene gösterilsin.',
     NOW() - interval '1 day', NULL, false),

    (6, 'Otonom Silahlar: Etik mi?',
     'otonom-silahlar-etik-mi',
     'Askeri AI sistemlerinin etik sınırları.',
     'Yapay Zeka', 7, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'tr', 2, NULL,
     NULL, NULL, NULL, 60, NULL, NULL,
     NOW() - interval '12 hours', NULL, false),

    (7, 'Eğitim Sistemi Reformu: Geleneksel mi, Dijital mi?',
     'egitim-sistemi-reformu-geleneksel-mi-dijital-mi',
     'Eğitimde dijital dönüşüm tartışması.',
     'Eğitim', 12, 'DRAFT', 'PANEL', 'PUBLIC', 'tr', 4, NULL,
     NULL, NULL, NULL, 90, NULL, 'Her panelist 10 dakika açılış yapacak.',
     NOW() - interval '6 hours', NULL, false),

    (8, 'Uzay Kolonizasyonu: Öncelik mi, Lüks mü?',
     'uzay-kolonizasyonu-oncelik-mi-luks-mu',
     'Mars kolonizasyonunun insanlık için anlamı.',
     'Bilim', 11, 'COMPLETED', 'FREE_FOR_ALL', 'PUBLIC', 'tr', 4, 3,
     NULL, NOW() - interval '1 day', NOW() - interval '1 day' + interval '1 hour', 60, NULL, NULL,
     NOW() - interval '3 days', NOW() - interval '1 day' + interval '1 hour', false),

    (9, 'Veri Gizliliği mı, Ulusal Güvenlik mi?',
     'veri-gizliligi-mi-ulusal-guvenlik-mi',
     'Devletin vatandaş verilerine erişim hakkı var mı?',
     'Hukuk', 7, 'LIVE', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, 3,
     NULL, NOW() - interval '10 minutes', NULL, 60, NULL, 'Kişisel veri kanununa atıf zorunlu.',
     NOW() - interval '2 hours', NOW() - interval '10 minutes', false),

    (10, 'Kripto Para: Geleceğin Para Birimi mi, Spekülasyon mu?',
     'kripto-para-gelecegin-para-birimi-mi',
     'Kripto paraların finansal sistemdeki yeri.',
     'Ekonomi', 5, 'COMPLETED', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, 5,
     NULL, NOW() - interval '2 days', NOW() - interval '2 days' + interval '1 hour', 60, NULL, NULL,
     NOW() - interval '5 days', NOW() - interval '2 days' + interval '1 hour', false),

    (11, 'Sporcular Yüksek Maaşı Hak Ediyor mu?',
     'sporcular-yuksek-maasi-hak-ediyor-mu',
     'Profesyonel sporcuların ücretlendirilmesi hakkında tartışma.',
     'Ekonomi', 9, 'SCHEDULED', 'FREE_FOR_ALL', 'PUBLIC', 'tr', 4, 3,
     NOW() + interval '3 days', NULL, NULL, 45, NULL, NULL,
     NOW() - interval '8 hours', NULL, false),

    (12, 'Nükleer Enerji: Çözüm mü, Tehdit mi?',
     'nukleer-enerji-cozum-mu-tehdit-mi',
     'Nükleer enerjinin temiz enerji geçişindeki rolü.',
     'Çevre', 4, 'DRAFT', 'ONE_VS_ONE', 'INVITE_ONLY', 'tr', 2, NULL,
     NULL, NULL, NULL, 60, NULL, 'Bilimsel kaynak zorunlu.',
     NOW() - interval '3 hours', NULL, false)
ON CONFLICT (slug) DO NOTHING;

SELECT setval('debates_debate_id_seq', (SELECT COALESCE(MAX(debate_id), 0) FROM debates));

-- Debate tags
INSERT INTO debate_tags (debate_id, tag_id) VALUES
    (1, 1), (1, 2), (1, 13),
    (2, 3), (2, 6),
    (3, 4), (3, 15),
    (4, 5), (4, 13),
    (5, 3), (5, 14),
    (6, 1), (6, 9), (6, 13),
    (7, 7), (7, 5),
    (8, 11), (8, 5), (8, 12),
    (9, 9), (9, 13),
    (10, 3), (10, 5),
    (11, 3), (11, 8),
    (12, 4), (12, 11), (12, 15)
ON CONFLICT (debate_id, tag_id) DO NOTHING;

-- Debate participants
INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at) OVERRIDING SYSTEM VALUE VALUES
    (1,  1, 1, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '10 days'),
    (2,  1, 2, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '10 days'),
    (3,  2, 3, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '7 days'),
    (4,  2, 5, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '7 days'),
    (5,  3, 4, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '2 days'),
    (6,  3, 6, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '2 days'),
    (7,  4, 5, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '1 day'),
    (8,  4, 1, 'FOR',      'PARTICIPANT',  'ACCEPTED', NOW() - interval '1 day'),
    (9,  4, 3, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '1 day'),
    (10, 4, 7, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '1 day'),
    (11, 5, 3, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '1 day'),
    (12, 5, 9, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '1 day'),
    (13, 6, 7, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '12 hours'),
    (14, 6, 8, 'AGAINST',  'PARTICIPANT',  'INVITED',   NOW() - interval '12 hours'),
    (15, 7, 12, 'MODERATOR', 'CREATOR',     'ACCEPTED', NOW() - interval '6 hours'),
    (16, 7, 6, 'FOR',      'PARTICIPANT',  'ACCEPTED', NOW() - interval '6 hours'),
    (17, 7, 10, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '6 hours'),
    (18, 7, 2, 'MODERATOR', 'PARTICIPANT',  'ACCEPTED', NOW() - interval '6 hours'),
    (19, 8, 11, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '3 days'),
    (20, 8, 13, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '3 days'),
    (21, 8, 14, 'FOR',      'PARTICIPANT',  'ACCEPTED', NOW() - interval '3 days'),
    (22, 8, 15, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '3 days'),
    (23, 9, 7, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '2 hours'),
    (24, 9, 2, 'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '2 hours'),
    (25, 9, 12, 'OBSERVER', 'PARTICIPANT',  'ACCEPTED', NOW() - interval '1 hour'),
    (26, 10, 5, 'FOR',     'CREATOR',     'ACCEPTED', NOW() - interval '5 days'),
    (27, 10, 1, 'AGAINST', 'PARTICIPANT',  'ACCEPTED', NOW() - interval '5 days'),
    (28, 10, 9, 'OBSERVER','PARTICIPANT',  'ACCEPTED', NOW() - interval '5 days'),
    (29, 11, 9, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '8 hours'),
    (30, 11, 13,'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '8 hours'),
    (31, 11, 3, 'FOR',      'PARTICIPANT',  'ACCEPTED', NOW() - interval '6 hours'),
    (32, 11, 15,'AGAINST',  'PARTICIPANT',  'ACCEPTED', NOW() - interval '6 hours'),
    (33, 12, 4, 'FOR',      'CREATOR',     'ACCEPTED', NOW() - interval '3 hours'),
    (34, 12, 8, 'AGAINST',  'PARTICIPANT',  'INVITED',   NOW() - interval '3 hours'),
    (35, 12, 10,'OBSERVER', 'PARTICIPANT',  'ACCEPTED', NOW() - interval '2 hours')
ON CONFLICT (debate_id, user_id) DO NOTHING;

SELECT setval('debate_participants_participant_id_seq', (SELECT COALESCE(MAX(participant_id), 0) FROM debate_participants));

-- Votes
INSERT INTO votes (vote_id, debate_id, voter_id, side, voted_at) OVERRIDING SYSTEM VALUE VALUES
    (1,  1, 3,  'FOR',      NOW() - interval '5 days' + interval '15 minutes'),
    (2,  1, 4,  'FOR',      NOW() - interval '5 days' + interval '20 minutes'),
    (3,  1, 5,  'FOR',      NOW() - interval '5 days' + interval '25 minutes'),
    (4,  1, 7,  'AGAINST',  NOW() - interval '5 days' + interval '30 minutes'),
    (5,  1, 8,  'AGAINST',  NOW() - interval '5 days' + interval '35 minutes'),
    (6,  2, 1,  'FOR',      NOW() - interval '3 days' + interval '15 minutes'),
    (7,  2, 2,  'AGAINST',  NOW() - interval '3 days' + interval '20 minutes'),
    (8,  2, 4,  'AGAINST',  NOW() - interval '3 days' + interval '25 minutes'),
    (9,  2, 6,  'FOR',      NOW() - interval '3 days' + interval '30 minutes'),
    (10, 2, 8,  'FOR',      NOW() - interval '3 days' + interval '35 minutes'),
    (11, 2, 10, 'FOR',      NOW() - interval '3 days' + interval '40 minutes'),
    (12, 2, 11, 'AGAINST',  NOW() - interval '3 days' + interval '45 minutes'),
    (13, 3, 1,  'FOR',      NOW() - interval '20 minutes'),
    (14, 3, 2,  'FOR',      NOW() - interval '15 minutes'),
    (15, 3, 3,  'AGAINST',  NOW() - interval '10 minutes'),
    (16, 4, 2,  'FOR',      NOW() - interval '10 minutes'),
    (17, 4, 4,  'AGAINST',  NOW() - interval '5 minutes'),
    (18, 8, 1,  'FOR',      NOW() - interval '1 day' + interval '20 minutes'),
    (19, 8, 3,  'AGAINST',  NOW() - interval '1 day' + interval '25 minutes'),
    (20, 8, 4,  'FOR',      NOW() - interval '1 day' + interval '30 minutes'),
    (21, 8, 6,  'AGAINST',  NOW() - interval '1 day' + interval '35 minutes'),
    (22, 8, 7,  'FOR',      NOW() - interval '1 day' + interval '40 minutes'),
    (23, 8, 9,  'FOR',      NOW() - interval '1 day' + interval '45 minutes'),
    (24, 9, 1,  'FOR',      NOW() - interval '8 minutes'),
    (25, 9, 3,  'FOR',      NOW() - interval '5 minutes'),
    (26, 9, 5,  'AGAINST',  NOW() - interval '3 minutes'),
    (27, 10, 2, 'FOR',      NOW() - interval '2 days' + interval '15 minutes'),
    (28, 10, 3, 'FOR',      NOW() - interval '2 days' + interval '20 minutes'),
    (29, 10, 4, 'AGAINST',  NOW() - interval '2 days' + interval '25 minutes'),
    (30, 10, 6, 'FOR',      NOW() - interval '2 days' + interval '30 minutes'),
    (31, 10, 7, 'AGAINST',  NOW() - interval '2 days' + interval '35 minutes'),
    (32, 10, 8, 'FOR',      NOW() - interval '2 days' + interval '40 minutes'),
    (33, 10, 10,'AGAINST',  NOW() - interval '2 days' + interval '45 minutes'),
    (34, 10, 11,'FOR',      NOW() - interval '2 days' + interval '50 minutes'),
    (35, 10, 12,'AGAINST',  NOW() - interval '2 days' + interval '55 minutes')
ON CONFLICT (debate_id, voter_id) DO NOTHING;

SELECT setval('votes_vote_id_seq', (SELECT COALESCE(MAX(vote_id), 0) FROM votes));

-- Debate outcomes (completed debates: 1, 2, 8, 10)
INSERT INTO debate_outcomes (outcome_id, debate_id, winning_side, result_type, total_votes_cast, for_votes, against_votes, summary, decided_at, created_at) OVERRIDING SYSTEM VALUE VALUES
    (1, 1, 'FOR',     'WINNER', 5, 3, 2, 'Çoğunluk AI''nın insanlığa fayda sağlayacağına inanıyor.',            NOW() - interval '5 days' + interval '1 hour', NOW() - interval '5 days' + interval '1 hour'),
    (2, 2, 'FOR',     'WINNER', 7, 4, 3, 'Serbest piyasa lehine hafif çoğunluk.',                                NOW() - interval '3 days' + interval '1 hour', NOW() - interval '3 days' + interval '1 hour'),
    (3, 8, 'FOR',     'WINNER', 6, 4, 2, 'Uzay kolonizasyonu uzun vadede öncelik olarak görülüyor.',              NOW() - interval '1 day' + interval '1 hour', NOW() - interval '1 day' + interval '1 hour'),
    (4, 10, 'FOR',    'WINNER', 9, 5, 4, 'Kripto paralar gelecek vaat ediyor ancak regülasyon şart.',             NOW() - interval '2 days' + interval '1 hour', NOW() - interval '2 days' + interval '1 hour')
ON CONFLICT (debate_id) DO NOTHING;

SELECT setval('debate_outcomes_outcome_id_seq', (SELECT COALESCE(MAX(outcome_id), 0) FROM debate_outcomes));
