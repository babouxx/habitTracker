-- Supprimer une catégorie détache ses tâches et habitudes au lieu de les bloquer.
ALTER TABLE task  DROP CONSTRAINT task_category_id_fkey,
                  ADD CONSTRAINT task_category_id_fkey FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE SET NULL;
ALTER TABLE habit DROP CONSTRAINT habit_category_id_fkey,
                  ADD CONSTRAINT habit_category_id_fkey FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE SET NULL;
-- Jamais utilisée : les habitudes n'ont pas de tags.
DROP TABLE habit_tag;
