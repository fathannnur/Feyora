require 'sinatra'
require 'json'
require_relative 'recommendation'


set :server, :webrick
set :bind, ENV['PORT'] ? '0.0.0.0' : '127.0.0.1'
set :port, ENV.fetch('PORT', '4567').to_i

get '/ready' do
  content_type :text
  'OK'
end


get '/health' do

  content_type :json

  {

    application: 'Feyora',

    service: 'Ruby Recommendation Engine',

    status: 'running'

  }.to_json

end


post '/recommend' do

  content_type :json

  begin

    data = JSON.parse(request.body.read)

    unless data.is_a?(Hash)

      halt 400, {

        error: 'Invalid request format'

      }.to_json

    end


    # Mengambil data buku

    books = data['books']


    preferences = data['preferences']


    unless books.is_a?(Array)

      halt 400, {

        error: 'Books must be an array'

      }.to_json

    end


    unless preferences.is_a?(Hash)

      halt 400, {

        error: 'Preferences must be an object'

      }.to_json

    end


    valid_books = books.all? do |book|

      book.is_a?(Hash) &&
      book['id'].is_a?(Integer)

    end


    unless valid_books

      halt 400, {

        error: 'Invalid book data'

      }.to_json

    end


    results = Recommendation.rank(

      books,

      preferences

    )

    puts "Request received from Java"

    puts "Total books: #{books.length}"

    puts "Preferences: #{preferences}"

    puts "Recommendation results:"


    results.each do |item|

      puts "Book ID #{item[:bookId]} = #{item[:score]}%"

    end


    {

      recommendations: results

    }.to_json


  rescue JSON::ParserError

    halt 400, {

      error: 'Invalid JSON format'

    }.to_json

  end

end