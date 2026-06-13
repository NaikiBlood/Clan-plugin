package clan.altar.model;

/**
 * «Сырая» строка алтаря из БД (без привязки к загруженному миру/чертежу).
 * Используется при сохранении/загрузке; после загрузки чертежей и миров
 * превращается в {@link AltarInstance}.
 *
 * @param id          id строки в БД (PRIMARY KEY AUTOINCREMENT); у одного клана может быть
 *                    несколько алтарей, поэтому идентичность — по id, не по clanId
 * @param clanId      id клана-владельца
 * @param world       имя мира ядра
 * @param x,y,z       координаты блока ядра
 * @param blueprintId id чертежа
 * @param activated   активирован ли алтарь
 */
public record AltarData(int id, int clanId, String world, int x, int y, int z,
                        String blueprintId, boolean activated) {
}
