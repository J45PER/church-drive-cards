import test from 'node:test';
import assert from 'node:assert/strict';
import { canAdd, addAisle, moveAisle, renameAisle, removeAisle, cleanName } from '../web/manager/pages/aisles.js';

const aisles = ['Fruit and veg', 'Dairy', 'Garden'];

test('a new aisle is cleaned, and never empty, repeated (any case) or the catch-all', () => {
  assert.equal(cleanName('  Pet   shop '), 'Pet shop');
  assert.equal(cleanName('x'.repeat(50)).length, 30);
  assert.deepEqual(addAisle(aisles, ' Pet  shop'), [...aisles, 'Pet shop']);
  for (const bad of ['', '  ', 'dairy', 'Unsorted', 'other']) assert.equal(canAdd(aisles, bad), false, bad);
  assert.equal(addAisle(aisles, 'dairy'), aisles);
});

test('an aisle moves up and down but not off either end', () => {
  assert.deepEqual(moveAisle(aisles, 1, -1), ['Dairy', 'Fruit and veg', 'Garden']);
  assert.deepEqual(moveAisle(aisles, 1, 1), ['Fruit and veg', 'Garden', 'Dairy']);
  assert.equal(moveAisle(aisles, 0, -1), aisles);
  assert.equal(moveAisle(aisles, 2, 1), aisles);
});

test('renaming keeps the place and refuses another aisle\'s name', () => {
  assert.deepEqual(renameAisle(aisles, 2, 'Garden centre'), ['Fruit and veg', 'Dairy', 'Garden centre']);
  assert.deepEqual(renameAisle(aisles, 2, 'GARDEN'), ['Fruit and veg', 'Dairy', 'GARDEN'], 'a change of case is allowed');
  assert.equal(renameAisle(aisles, 2, 'dairy'), aisles);
  assert.equal(renameAisle(aisles, 2, 'Unsorted'), aisles);
  assert.equal(renameAisle(aisles, 2, ' '), aisles);
});

test('removing takes one aisle out', () => {
  assert.deepEqual(removeAisle(aisles, 1), ['Fruit and veg', 'Garden']);
});
