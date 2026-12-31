class Recommendation

  WEIGHTS = {
    'genre' => 5,
    'mood' => 3,
    'purpose' => 3
  }.freeze

  def self.normalize(value)

    value.to_s.strip.downcase

  end

  def self.rank(books, preferences)

    selected = WEIGHTS.keys.select do |key|

      !normalize(preferences[key]).empty?

    end

    minutes = preferences['minutes'].to_i

    time_selected = minutes > 0

    maximum = selected.sum do |key|

      WEIGHTS[key]

    end


    if time_selected

      maximum += 2

    end

    results = books.map do |book|

      points = 0

      reasons = []

      selected.each do |key|

        if normalize(book[key]) ==
           normalize(preferences[key])

          points += WEIGHTS[key]

          reasons << key

        end

      end

      reading_time = book['readingMinutes'].to_i


      if time_selected &&
         reading_time > 0 &&
         reading_time <= minutes

        points += 2

        reasons << 'minutes'

      end

      if maximum == 0

        score = 0

        reasons << 'explore'

      else

        score = (100.0 * points / maximum).round

      end

      {
        bookId: book['id'],
        score: score,
        reasons: reasons
      }

    end


    if maximum > 0

      results = results.select do |item|

        item[:score] > 0

      end

    end

    results = results.sort_by do |item|

      [-item[:score], item[:bookId]]

    end

    results.first(6)

  end

end