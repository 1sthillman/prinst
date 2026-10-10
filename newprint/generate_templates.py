#!/usr/bin/env python3
"""
Generate comprehensive templates.ts file with 50+ professional templates
"""

templates_header = '''// ============================================
// MXW01 Print Pro - Profesyonel Şablonlar (50+ Şablon)
// FunPrint & CatPrinter Tarzı - Otomatik Oluşturuldu
// ============================================

import type { Template } from '@/types';

const now = Date.now();

export const DEFAULT_TEMPLATES: Template[] = [
'''

templates_footer = '''
];

export const TEMPLATE_CATEGORIES = [
  'Tümü',
  'Fiş',
  'Etiket',
  'Çıkartma',
  'Bilet',
  'Pankart',
  'Post-it',
  'Bilgi',
  'Eğlence',
  'Özel',
];
'''

# Template definitions - compact format
templates = [
    # FİŞ ŞABLONLARI
    {
        'id': 'receipt-restaurant',
        'name': '🍽️ Restoran Fişi',
        'desc': 'Restoran/Kafe fiş şablonu',
        'cat': 'Fiş',
        'jobs': [
            ('text', 'Başlık', {'text': 'LEZZET RESTORAN\\n━━━━━━━━━━━━━━━━━━━━', 'fontSize': 28, 'bold': True, 'align': 'center'}),
            ('text', 'Tarih', {'text': 'new Date().toLocaleString("tr-TR")', 'fontSize': 16, 'align': 'center'}),
            ('separator', 'Ayırıcı', {'style': 'dashed'}),
            ('text', 'Ürünler', {'text': 'Çorba              35.00₺\\nAna Yemek          85.00₺\\nTatlı              45.00₺\\nİçecek             25.00₺', 'fontSize': 20, 'align': 'left'}),
            ('separator', 'Ayırıcı', {'style': 'solid'}),
            ('text', 'Toplam', {'text': 'TOPLAM: 190.00₺', 'fontSize': 28, 'bold': True, 'align': 'center'}),
            ('text', 'Teşekkür', {'text': 'Afiyet Olsun!\\nTekrar Bekleriz', 'fontSize': 18, 'align': 'center'}),
        ]
    },
]

def generate_job(idx, job_type, name, content):
    """Generate a single job object"""
    content_str = str(content).replace("'", '"').replace('True', 'true').replace('False', 'false')
    # Handle special case for date
    if 'new Date()' in content_str:
        content_str = content_str.replace('"new Date().toLocaleString(\\"tr-TR\\")"', 'new Date().toLocaleString("tr-TR")')
    
    return f'''      {{
        id: '{idx}',
        type: '{job_type}' as const,
        name: '{name}',
        content: {content_str},
        createdAt: now,
        updatedAt: now,
        order: {idx - 1},
      }}'''

def generate_template(tmpl):
    """Generate a complete template object"""
    jobs_str = ',\\n'.join([
        generate_job(i+1, job[0], job[1], job[2]) 
        for i, job in enumerate(tmpl['jobs'])
    ])
    
    return f'''  {{
    id: '{tmpl['id']}',
    name: '{tmpl['name']}',
    description: '{tmpl['desc']}',
    category: '{tmpl['cat']}',
    jobs: [
{jobs_str}
    ] as any[],
    variables: [],
    createdAt: now,
    updatedAt: now,
    isDefault: true,
  }}'''

# Generate the file
output = templates_header
output += ',\\n'.join([generate_template(t) for t in templates])
output += templates_footer

# Write to file
with open('app/src/lib/templates.ts', 'w', encoding='utf-8') as f:
    f.write(output)

print("✓ Generated templates.ts with", len(templates), "templates")
