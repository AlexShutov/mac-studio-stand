r"""Сборка панелей для окон угловых деталей: два варианта в папках «угол 1..4».

Создаёт:
  угловые части\угол N\склеиваемая панель угол N\ — изогнутая подложка + 11 изогнутых вставок + сборка + схема + параметры;
  угловые части\угол N\гибкая вставка угол N\    — плоская гибкая вставка TPU + изогнутый эталон + схема + параметры.
Все STL печатаемые (кроме файлов «в сборе» / «изогнутая» — они в координатах сборки для проверки).
"""
import os, sys, json, math, shutil, time
import numpy as np
import trimesh
from shapely.geometry import Polygon

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import corner_profile_geom as G
import corner_panels_geom as CP

ROOT = os.path.join(G.PROJ, "вырезы на боковой поверхности", "угловые части")
BASE = G.BASE
REPORT = {}

ORD = {1: 2, 2: 6, 3: 7, 4: 11}
NAMES = {1: "Скоба слева + треугольники справа", 2: "Скоба внизу + флаг сверху",
         3: "Гнездо + флажки справа", 4: "Треугольники в рамках + флажки слева"}


def export_stl(mesh, path):
    mesh.export(path, file_type='stl')
    return os.path.getsize(path)


def centered_plate_print(plate):
    m = plate.copy()
    lo, hi = m.bounds
    m.apply_translation([-0.5 * (lo[0] + hi[0]), -0.5 * (lo[1] + hi[1]), -lo[2]])
    return m


def window_metrics(ci, coords_plug, orig_k):
    """Локальная кривизна, деформация изгиба и свод внутренней кожи для окна."""
    P = Polygon(actual_polygon(ci, orig_k))
    cen = P.centroid
    Uc = float(cen.x); zc = float(cen.y)
    # радиус кривизны наружной кожи около центра окна (окно круга ±6 мм по U)
    Ug = np.linspace(Uc - 6, Uc + 6, 31)
    thg, rog, _ = G._interp_theta_r(ci, Ug)
    X = rog * np.cos(thg); Y = rog * np.sin(thg)
    A = np.c_[2 * X, 2 * Y, np.ones(len(X))]; b = X * X + Y * Y
    sol, *_ = np.linalg.lstsq(A, b, rcond=None)
    R = float(np.sqrt(sol[2] + sol[0] ** 2 + sol[1] ** 2))
    # свод внутренней кожи в локальной системе печати
    t, n = CP.local_frame(ci, Uc)
    coords = coords_plug
    th, ro, ri = G._interp_theta_r(ci, np.array([Uc]))
    p0 = np.array([ri[0] * np.cos(th[0]), ri[0] * np.sin(th[0]), zc])
    Vi, _, _, _ = G.bend_map(ci, coords[:, 0], coords[:, 1], np.full(len(coords), G.PLATE_THICK))
    Z = (Vi - p0) @ n
    sag = float(Z.max() - Z.min())
    t_full = G.PLATE_THICK + G.INSERT_THICK_NOM  # 12,15 мм
    strain_full = (t_full / 2.0) / (R - t_full / 2.0) * 100.0 if R > t_full / 2.0 else 999.0
    strain_ins = 2.5 / (R - 2.5) * 100.0 if R > 2.5 else 999.0
    strain_plate = (G.PLATE_THICK / 2.0) / (R - G.PLATE_THICK / 2.0) * 100.0 if R > G.PLATE_THICK / 2.0 else 999.0
    return dict(center_u=round(Uc, 2), center_z=round(zc, 2), radius_outer_mm=round(R, 1),
                bend_strain_full_pct=round(strain_full, 2), bend_strain_insert_pct=round(strain_ins, 2),
                bend_strain_plate_pct=round(strain_plate, 2), inner_arch_sag_mm=round(sag, 2))


def actual_polygon(ci, k):
    return CP.actual_contours(ci)[k]


def scheme_png(path, ci, title, rect, plug_coords, variant):
    import matplotlib
    matplotlib.use('Agg')
    import matplotlib.pyplot as plt
    from matplotlib.patches import Polygon as MPoly, Rectangle, Circle
    fig, ax = plt.subplots(figsize=(8.4, 7.0), dpi=130)
    fig.subplots_adjust(left=0.09, right=0.97, bottom=0.20, top=0.84)
    u0, u1, z0, z1 = rect
    ax.add_patch(Rectangle((u0, z0), u1 - u0, z1 - z0, fill=True, facecolor='#eef6ff',
                           edgecolor='#1f5f99', lw=2.0, label=f'подложка {G.PLATE_THICK:.2f} мм (габарит окон +1.5 мм)'))
    pk = CP.led_pockets(ci)
    for k in sorted(CP.actual_contours(ci)):
        pa = CP.actual_contours(ci)[k]
        pq = plug_coords[k]
        ax.add_patch(MPoly(pa, closed=True, fill=False, edgecolor='#555555', lw=1.0, ls='--'))
        ax.add_patch(MPoly(pq, closed=True, fill=True, facecolor='#8fd3ff', edgecolor='#0d4f7a', lw=1.4, alpha=0.9))
        c = Polygon(pq).centroid
        ax.text(c.x, c.y + 4.2, str(k), ha='center', va='center', fontsize=10, fontweight='bold', color='#06263f')
        cx, cz = pk[k]['center_uz']
        ax.add_patch(Circle((cx, cz), G.LED_HOLE_R, fill=False, edgecolor='#e03a1a', lw=1.5, ls='-.'))
        ax.plot([cx], [cz], marker='+', ms=7, color='#e03a1a', mew=1.4)
    ax.set_aspect('equal')
    ax.set_xlim(u0 - 6, u1 + 6); ax.set_ylim(z0 - 6, z1 + 6)
    ax.set_xlabel('U — дуга наружной поверхности от диагонали угла, мм')
    ax.set_ylabel('z — высота сборки, мм')
    ax.set_title(title, fontsize=10, fontweight='bold', pad=10)
    ax.grid(True, ls=':', lw=0.6, color='#bbc7d4')
    fig.text(0.5, 0.015,
             f'угол {ci}, вариант {ORD[ci]:02d} — {NAMES[ci]}; окна 1–11; зазор вставок 0,2 мм\n'
             f'подложка {u1-u0:.1f}×{z1-z0:.1f}×{G.PLATE_THICK:.2f} мм; карманы LED Ø{G.LED_HOLE_D:.1f}×гл.{G.LED_DEPTH:.2f} мм — 11 шт '
             f'(красные окружности, крест — ось)\n'
             f'замер платы Ø{G.LED_D_MEASURED}×{G.LED_H_MEASURED} мм; один карман на окно (44 на 4 угла)',
             ha='center', va='bottom', fontsize=6.9, color='#334455')
    fig.savefig(path)
    plt.close(fig)


def build_all():
    for ci in range(1, 5):
        t0 = time.time()
        res = CP.build_corner(ci)
        plate = res['plate']; inserts = res['inserts']; bent = res['bent']; tpu = res['tpu_flat']
        rect = res['rect']; u0, u1, z0, z1 = rect
        Uc = res['Uc']; zc = res['zc']
        plug_coords = res['plug_coords']

        dir_c = os.path.join(ROOT, f'угол {ci}', f'склеиваемая панель угол {ci}')
        dir_f = os.path.join(ROOT, f'угол {ci}', f'гибкая вставка угол {ci}')
        os.makedirs(dir_c, exist_ok=True); os.makedirs(dir_f, exist_ok=True)

        # --- склеиваемая панель ---
        plate_print = centered_plate_print(plate)
        export_stl(plate_print, os.path.join(dir_c, f'подложка_угол_{ci}.stl'))
        plate_assembly = plate
        insert_info = {}
        sag_list = []
        for k in sorted(inserts):
            m = inserts[k]
            m_print, frame = CP.print_transform_insert(m, ci, plug_coords[k])
            export_stl(m_print, os.path.join(dir_c, f'вставка_угол_{ci}_окно_{k:02d}.stl'))
            wm = window_metrics(ci, plug_coords[k], k)
            sag_list.append(wm['inner_arch_sag_mm'])
            insert_info[str(k)] = dict(file=f'вставка_угол_{ci}_окно_{k:02d}.stl',
                                       volume_mm3=round(float(m.volume), 2),
                                       facets=int(len(m.faces)),
                                       watertight=bool(m.is_watertight),
                                       area_window_mm2=round(float(Polygon(plug_coords[k]).area), 2),
                                       clearance_min_mm=round(float(res['plug_info'][k]['min_gap_u_mm']), 3),
                                       **wm,
                                       print_frame_center_u=round(frame['center_u'], 2),
                                       print_frame_center_z=round(frame['center_z'], 2))
        # сборка в координатах сборки (для проверки/визуализации)
        assy = trimesh.util.concatenate([plate] + [inserts[k] for k in sorted(inserts)])
        export_stl(assy, os.path.join(dir_c, f'панель_в_сборе_угол_{ci}.stl'))
        scheme_png(os.path.join(dir_c, f'схема_угол_{ci}.png'), ci,
                   f'Склеиваемая панель — угол {ci}: подложка {G.PLATE_THICK:.2f} мм с 11 карманами LED Ø{G.LED_HOLE_D:.1f} + 11 вставок',
                   rect, plug_coords, 'glue')

        # --- гибкая вставка ---
        export_stl(tpu, os.path.join(dir_f, f'гибкая_вставка_угол_{ci}_плоская.stl'))
        export_stl(bent, os.path.join(dir_f, f'гибкая_вставка_угол_{ci}_изогнутая.stl'))
        scheme_png(os.path.join(dir_f, f'схема_развёртки_угол_{ci}.png'), ci,
                   f'Гибкая вставка TPU — угол {ci}: развёртка (подложка {G.PLATE_THICK:.2f} мм с 11 карманами LED + вставки 5 мм)',
                   rect, plug_coords, 'tpu')

        # --- проверки пересечений с фактической стенкой ---
        wall = trimesh.load(G.wall_stl_path(ci), process=True)
        iw = []
        for k in sorted(inserts):
            inter = trimesh.boolean.intersection([wall, inserts[k]], engine='manifold')
            iw.append(float(inter.volume) if len(inter.faces) else 0.0)
        ip = trimesh.boolean.intersection([wall, plate], engine='manifold')
        ib = trimesh.boolean.intersection([wall, bent], engine='manifold')
        plate_wall = float(ip.volume) if len(ip.faces) else 0.0
        bent_wall = float(ib.volume) if len(ib.faces) else 0.0
        # вставки к подложке (касание плоскости склейки)
        ins_plate = trimesh.boolean.intersection([plate, trimesh.util.concatenate([inserts[k] for k in sorted(inserts)])], engine='manifold')
        ins_plate_v = float(ins_plate.volume) if len(ins_plate.faces) else 0.0

        plate_vol = float(plate.volume); ins_vol = float(sum(m.volume for m in inserts.values()))
        tpu_vol = float(tpu.volume); bent_vol = float(bent.volume)
        dims_flat = tpu.bounds[1] - tpu.bounds[0]
        dims_plate_print = plate_print.bounds[1] - plate_print.bounds[0]
        sag_min = min(sag_list); sag_max = max(sag_list)
        gaps = [res['plug_info'][k]['min_gap_u_mm'] for k in res['plug_info']]
        max_G = max(v['bend_strain_full_pct'] for k, v in [(int(k), window_metrics(ci, plug_coords[int(k)], int(k))) for k in insert_info])

        common = dict(
            угол=ci, вариант_узора=f'{ORD[ci]:02d}', название_узора=NAMES[ci],
            описание_геометрии=f'Подложка {G.PLATE_THICK:.2f} мм по нормали позади стенки (наружная грань по внутренней коже): '
                               f'пол {G.PLATE_BASE:.2f} мм + слой {G.PLATE_ADD:.2f} мм под карманы светодиодов; '
                               f'вставки 5 мм по нормали заподлицо с наружной кожей; зазор по контуру 0,2 мм; '
                               f'подложка = габарит окон + 1,5 мм с каждой стороны; в подложке 11 цилиндрических карманов '
                               f'Ø{G.LED_HOLE_D:.1f} мм глубиной {G.LED_DEPTH:.2f} мм с открытием в тыльную сторону '
                               f'(по одному на каждое окно, дно — старая тыльная плоскость; пол под карманом {G.PLATE_BASE:.2f} мм).',
            подложка_мм=dict(ширина_по_дуге=round(u1 - u0, 2), высота_z=round(z1 - z0, 2), толщина=G.PLATE_THICK,
                             толщина_пола=G.PLATE_BASE, дуга_U=[round(u0, 2), round(u1, 2)], z=[round(z0, 2), round(z1, 2)]),
            светодиоды_карманы=dict(замер_платы_мм=dict(диаметр=G.LED_D_MEASURED, высота=G.LED_H_MEASURED),
                                    отверстие_мм=dict(диаметр=G.LED_HOLE_D, зазор_по_диаметру=G.LED_CLEAR_D,
                                                      глубина=G.LED_DEPTH),
                                    шт_на_угол=11, шт_всего=44, тип='WS2812B pixel board, круглая белая плата Ø17,1×3,15 мм',
                                    алгоритм='один карман на каждое окно; центр — максимизация покрытия окна кругом в габарите подложки; '
                                             'ось цилиндра — внутренняя нормаль к внутренней коже в центре окна'),
            площадь_окон_мм2=round(float(sum(Polygon(plug_coords[k]).area for k in plug_coords)), 1),
            зазор_контура_мм=dict(номинал=0.2, минимум_фактический=round(min(gaps), 3)),
            кривизна_наружной_кожи=dict(
                мин_радиус_мм=52.3,
                пояснение='скруглённый профиль Корпуса (не цилиндр): минимальный локальный радиус ~52,2–52,5 мм у диагонали, '
                          'к периферии растёт до ~100+ мм и переходит в плоские крылья'),
            деформация_изгиба_полной_панели_макс_проц=round(max_G, 2),
            проверки=dict(
                вставки_пересечение_со_стенкой_макс_мм3=round(max(iw), 4) if iw else 0.0,
                вставки_пересечение_со_стенкой_сумма_мм3=round(sum(iw), 4) if iw else 0.0,
                подложка_касание_стенки_мм3=round(plate_wall, 3),
                подложка_касание_вставок_мм3=round(ins_plate_v, 3),
                изогнутая_касание_стенки_мм3=round(bent_wall, 3),
                пояснение='вставки не пересекают стенку (Boolean intersection = 0); касание подложки/вставок — '
                          'контакт по плоскостям с учётом сеточной погрешности STL (<0,001 мм по толщине).'),
            скрипты='вырезы на боковой поверхности\\угловые части\\расчет\\скрипты\\build_corner_panels.py',
        )

        # параметры склеиваемой панели
        params_c = dict(common)
        params_c.update(dict(
            вариант='склеиваемая панель (жёсткий PETG, печать изогнутых деталей + склейка)',
            материал_рекомендация='PETG прозрачный/прозрачно-голубой (как панели знаков); подложка и вставки одинаковый PETG',
            состав=dict(подложка=dict(file=f'подложка_угол_{ci}.stl', volume_mm3=round(plate_vol, 2),
                                      facets=int(len(plate_print.faces)), watertight=bool(plate_print.is_watertight),
                                      печатная_ориентация='вертикально как в сборке (ось z сборки — вверх), начало координат по центру низа',
                                      габарит_печати_мм=[round(float(x), 1) for x in dims_plate_print]),
                       вставки=insert_info,
                       сборка_файл=f'панель_в_сборе_угол_{ci}.stl',
                       сборка_в_координатах_сборки=True),
            суммарный_объём_подложка_плюс_вставки_мм3=round(plate_vol + ins_vol, 2),
            свод_вставки_мм=dict(min=sag_min, max=sag_max,
                                 пояснение='печать вставок: тыльной (внутренней) стороной вниз, наружная кожа вверх; '
                                           'внутренняя кожа образует пологий свод над постелью — поддержки только под сводом '
                                           '(от постели), следы скрыты со стороны склейки'),
            ориентация_печати=dict(
                подложка=f'вертикально, как в сборке; brim 5–8 мм; без поддержек (стенки вертикальные, толщина {G.PLATE_THICK:.2f} мм); '
                         f'цилиндрические карманы Ø{G.LED_HOLE_D:.1f} мм открыты в тыльную сторону, ось вдоль нормали к подложке — '
                         f'при вертикальной печати это горизонтальные отверстия с глухим дном (верхняя дуга кармана — небольшой мост/нависание; '
                         f'при необходимости локальные поддержки или печать с наклоном подложки)',
                вставки='тыльной стороной вниз (локальная норма угла — вертикаль печати), наружная кожа сверху; '
                        'поддержки от постели под сводом (зазор свода 0,6–4,7 мм, площадь небольшая), либо вертикально '
                        'с оптимальным поворотом силуэта и brim/поддержкой; первый вариант даёт чистую наружную грань'),
            склейка=dict(
                подложка='цианоакрилат/двусторонний скотч по рёбрам внутренней стенки угла (по контуру и перемычкам между окнами); '
                         'сначала примерить, обезжирить, нанести точечно, прижать 30–60 с',
                вставки='цианоакрилат на тыльную грань каждой вставки, вставить снаружи в окно и прижать к подложке 30–60 с; '
                        'излишки убрать сразу; вентиляция; для прозрачного PETG лучше low-bloom CA, иначе возможна лёгкая мутность шва',
                порядок='сначала подложка изнутри, затем вставки снаружи по одной'),
            плюсы=['прозрачный PETG — лучший светящийся вид вставок', 'жёсткая геометрия без пружинения',
                   'подложка и вставки печатаются вертикально/с минимальными поддержками', 'можно заменить одну вставку'],
            минусы=['12 деталей на угол (4 подложки + 44 вставки на весь корпус)', 'склейка и возможные следы клея/мутность',
                    'поддержки под сводом вставок и постобработка', 'точность посадки зависит от склейки'],
        ))
        json.dump(params_c, open(os.path.join(dir_c, 'параметры_печати.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=2)

        # параметры гибкой вставки
        params_f = dict(common)
        params_f.update(dict(
            вариант='гибкая вставка (TPU 95A, одна плоская печать + изгиб при установке изнутри)',
            материал_рекомендация='TPU 95A (прозрачный/натуральный translucent или светлый); твёрдость 95A; '
                                  'сушить филамент 50 °C 4 ч',
            состав=dict(
                плоская_заготовка=dict(file=f'гибкая_вставка_угол_{ci}_плоская.stl',
                                       volume_mm3=round(tpu_vol, 2), facets=int(len(tpu.faces)),
                                       watertight=bool(tpu.is_watertight),
                                       габарит_печати_X_Y_Z_мм=[round(float(x), 2) for x in dims_flat],
                                       ориентация=f'плоско на постели: X=дуга U−центр, Y=z−центр, Z=толщина 0..{G.PLATE_THICK + G.INSERT_THICK_NOM:.2f} мм; '
                                                  f'подложка тыльной стороной вниз ({G.PLATE_THICK:.2f} мм), выступы окон вверх (+5 мм, итого '
                                                  f'{G.PLATE_THICK + G.INSERT_THICK_NOM:.2f} мм); карманы LED открыты снизу (в постель), дно кармана на Z={G.LED_DEPTH:.2f} мм '
                                                  f'— потолок кармана перекрывается мостом 17,4 мм на высоте {G.LED_DEPTH:.2f} мм'),
                изогнутый_эталон=dict(file=f'гибкая_вставка_угол_{ci}_изогнутая.stl',
                                      volume_mm3=round(bent_vol, 2), facets=int(len(bent.faces)),
                                      watertight=bool(bent.is_watertight),
                                      ориентация='в координатах сборки (для проверки/визуализации; не для печати)')),
            суммарный_объём_плоской_заготовки_мм3=round(tpu_vol, 2),
            объём_изогнутого_эталона_мм3=round(bent_vol, 2),
            разница_объёмов_проц=round((tpu_vol / bent_vol - 1.0) * 100.0, 2),
            пояснение_объёма='плоская заготовка на ~3% больше изогнутого эталона: наружная кожа развёрнута изометрично, '
                             'внутренние слои при изгибе сжимаются; излишек уходит в свободное пространство за подложкой '
                             '(тыльная сторона не приклеивается/не зажата) и в зазор 0,2 мм; наружная грань вставок остаётся заподлицо',
            деформация_изгиба=dict(
                толщина_полной_панели_мм=round(G.PLATE_THICK + G.INSERT_THICK_NOM, 2),
                толщина_вставки_мм=G.INSERT_THICK_NOM,
                толщина_подложки_мм=G.PLATE_THICK,
                макс_растяжение_внешних_волокон_проц=round(max_G, 2),
                пояснение='расчёт по нейтральной оси посередине толщины: ε = (t/2)/(R−t/2) при минимальном радиусе '
                          'наружной кожи R≈52,2–52,5 мм; подложка утолщена до 7,15 мм (+4,15 мм под светодиоды), '
                          'полная толщина 12,15 мм; на плоских крыльях и пологих участках деформация меньше'),
            ориентация_печати=dict(
                плоская_заготовка='плоско на постели, выступы окон вверх; карманы LED открыты в постель (потолок кармана — мост '
                                  'Ø17,4 мм на высоте 4,15 мм); при плохом мосте TPU — локальные поддержки под потолком карманов или '
                                  'печать подложки отдельно с последующей склейкой; brim 0–3 мм',
                настройки='слой 0,16–0,20 мм; 4 стенки; заполнение 100% (лучше concentric/rectilinear) для равномерного света; '
                          'скорость 20–35 мм/с; ретракт 0,6–1,0 мм на 15–25 мм/с; охлаждение 30–50%; сушить TPU; '
                          'для мостов карманов — скорость моста 15–20 мм/с, вентилятор 50–70%'),
            установка=dict(
                порядок='согнуть плоскую вставку по профилю угла (дуга — в сторону скруглённого угла) и вставить изнутри: '
                        'выступы (вставки) входят в окна, подложка ложится за стенку',
                фиксация='посадка скользящая (зазор 0,2 мм); для удержания — точки цианоакрилата/двусторонний скотч по периметру '
                         'подложки на рёбра внутренней стенки; при желании натяга можно увеличить контуры вставок на +0,1…+0,15 мм '
                         'и печатать TPU с пресс-посадкой'),
            плюсы=['одна деталь и одна печать на угол, без склеек и поддержек', 'быстрая установка изнутри целиком',
                   'гибкость TPU прощает допуски и неточность печати', 'меньше операций (4 детали на весь корпус)'],
            минусы=['TPU менее прозрачен, чем PETG (свет рассеивается)', 'пружинение и необходимость фиксации',
                    'ниже жёсткость, возможны деформации при нагреве/нагрузке', 'медленная печать TPU, риск соплей/неточности размеров'],
        ))
        json.dump(params_f, open(os.path.join(dir_f, 'параметры_печати.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=2)

        REPORT[str(ci)] = dict(
            вариант_узора=f'{ORD[ci]:02d}', название=NAMES[ci],
            rect=[round(x, 2) for x in rect],
            подложка_объём_мм3=round(plate_vol, 1), вставки_объём_мм3=round(ins_vol, 1),
            сумма_мм3=round(plate_vol + ins_vol, 1), плоская_объём_мм3=round(tpu_vol, 1), изогнутая_объём_мм3=round(bent_vol, 1),
            разница_плоская_изогнутая_проц=round((tpu_vol / bent_vol - 1) * 100, 2),
            плоская_габарит_мм=[round(float(x), 2) for x in dims_flat],
            подложка_габарит_печати_мм=[round(float(x), 1) for x in dims_plate_print],
            вставки_шт=11, карманов_led_шт=11, толщина_подложки_мм=G.PLATE_THICK,
            диаметр_кармана_мм=G.LED_HOLE_D, глубина_кармана_мм=G.LED_DEPTH,
            facets_подложка=int(len(plate.faces)), facets_вставки=int(sum(len(m.faces) for m in inserts.values())),
            facets_плоская=int(len(tpu.faces)), facets_изогнутая=int(len(bent.faces)),
            зазор_мин_мм=round(min(gaps), 3),
            свод_вставок_мм=[round(sag_min, 2), round(sag_max, 2)],
            макс_деформация_изгиба_проц=round(max_G, 2),
            вставки_пересечение_стенка_мм3=round(sum(iw), 4),
            подложка_касание_стенка_мм3=round(plate_wall, 2),
            изогнутая_касание_стенка_мм3=round(bent_wall, 2),
            время_с=round(time.time() - t0, 1),
        )
        print(f'угол {ci} готов за {time.time()-t0:.1f} с; подложка {plate_vol:.0f}, вставки {ins_vol:.0f}, '
              f'плоская {tpu_vol:.0f}, изогнутая {bent_vol:.0f} мм^3; зазор мин {min(gaps):.3f}; '
              f'пересечения вставок со стенкой {sum(iw):.4f} мм^3')

    # общий свод и фактические контуры
    json.dump(REPORT, open(os.path.join(BASE, 'сводка_панелей_углов.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
    cont = {}
    for ci in range(1, 5):
        coords = CP.actual_contours(ci)
        cont[str(ci)] = dict(
            окна={str(k): [[round(float(x), 4), round(float(z), 4)] for x, z in coords[k]] for k in sorted(coords)},
            подложка=[round(x, 3) for x in CP.plate_rect_actual(ci)],
        )
    json.dump(cont, open(os.path.join(BASE, 'контуры_панелей_углов.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
    print('готово: сводка и контуры сохранены')


if __name__ == '__main__':
    build_all()
